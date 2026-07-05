"""Use cases: the only place where domain objects and ports are orchestrated."""

import asyncio
from collections.abc import Awaitable, Callable
from dataclasses import dataclass

from orchestrator.application.errors import ConversationNotFoundError, LLMUnavailableError
from orchestrator.application.events import LLM_USAGE_TOPIC, build_tokens_consumed_envelope
from orchestrator.application.ports import (
    ChatMessage,
    ClockPort,
    Completion,
    ConversationRepositoryPort,
    IdGeneratorPort,
    LLMProviderPort,
    UsageEventPublisherPort,
)
from orchestrator.application.resilience import (
    CircuitBreaker,
    CircuitOpenError,
    retry_with_backoff,
)
from orchestrator.domain.conversation import Conversation
from orchestrator.domain.message import Message, MessageAuthor
from orchestrator.domain.routing import ModelChoice, ModelRoutingPolicy, TaskType
from orchestrator.domain.token_budget import TokenBudget


class StartConversation:
    """Create a new, empty conversation for a user."""

    def __init__(
        self,
        repository: ConversationRepositoryPort,
        id_generator: IdGeneratorPort,
        default_token_budget: int,
    ) -> None:
        self._repository = repository
        self._ids = id_generator
        self._default_token_budget = default_token_budget

    async def execute(self, user_id: str, token_budget: int | None = None) -> Conversation:
        """Create and persist a conversation with the given (or default) budget."""
        conversation = Conversation(
            id=self._ids.new_id(),
            user_id=user_id,
            budget=TokenBudget(limit=token_budget or self._default_token_budget),
        )
        await self._repository.save(conversation)
        return conversation


class GetConversation:
    """Read a conversation owned by the caller."""

    def __init__(self, repository: ConversationRepositoryPort) -> None:
        self._repository = repository

    async def execute(self, conversation_id: str, user_id: str) -> Conversation:
        """Return the conversation; ownership mismatch is reported as not found."""
        conversation = await self._repository.get(conversation_id)
        if conversation is None or conversation.user_id != user_id:
            raise ConversationNotFoundError(f"conversation {conversation_id} not found")
        return conversation


class ArchiveConversation:
    """Archive a conversation so it stops accepting messages."""

    def __init__(self, repository: ConversationRepositoryPort) -> None:
        self._repository = repository
        self._reader = GetConversation(repository)

    async def execute(self, conversation_id: str, user_id: str) -> Conversation:
        """Archive and persist; archiving twice raises ConversationArchivedError."""
        conversation = await self._reader.execute(conversation_id, user_id)
        conversation.archive()
        await self._repository.save(conversation)
        return conversation


@dataclass(frozen=True, slots=True)
class SendMessageResult:
    """Outcome of one user message: the reply plus routing and token accounting."""

    conversation: Conversation
    reply: Message
    model: str
    provider: str
    input_tokens: int
    output_tokens: int


class SendMessage:
    """Answer a user message.

    Pipeline: load aggregate -> check invariants -> route model (Strategy) ->
    call LLM through retry + circuit breaker with a fallback chain ->
    record the exchange (budget consumption) -> persist -> publish usage event.
    """

    def __init__(
        self,
        *,
        repository: ConversationRepositoryPort,
        llm: LLMProviderPort,
        publisher: UsageEventPublisherPort,
        clock: ClockPort,
        id_generator: IdGeneratorPort,
        routing_policy: ModelRoutingPolicy,
        breaker: CircuitBreaker,
        retry_attempts: int = 3,
        retry_base_delay: float = 0.05,
        sleep: Callable[[float], Awaitable[None]] = asyncio.sleep,
    ) -> None:
        self._repository = repository
        self._llm = llm
        self._publisher = publisher
        self._clock = clock
        self._ids = id_generator
        self._routing_policy = routing_policy
        self._breaker = breaker
        self._retry_attempts = retry_attempts
        self._retry_base_delay = retry_base_delay
        self._sleep = sleep

    async def execute(
        self,
        conversation_id: str,
        user_id: str,
        content: str,
        task_type: TaskType = TaskType.CHAT,
    ) -> SendMessageResult:
        """Process one user message and return the assistant reply."""
        conversation = await self._repository.get(conversation_id)
        if conversation is None or conversation.user_id != user_id:
            raise ConversationNotFoundError(f"conversation {conversation_id} not found")
        conversation.ensure_user_turn()
        conversation.ensure_budget_available()

        route = self._routing_policy.route(content, task_type)
        prompt = [
            *(
                ChatMessage(role=message.author.value, content=message.content)
                for message in conversation.messages
            ),
            ChatMessage(role=MessageAuthor.USER.value, content=content),
        ]
        completion, choice = await self._complete_with_fallback(route, prompt)

        conversation.record_exchange(
            Message(MessageAuthor.USER, content, completion.input_tokens),
            Message(MessageAuthor.ASSISTANT, completion.text, completion.output_tokens),
        )
        await self._repository.save(conversation)

        occurred_at = self._clock.now()
        envelope = build_tokens_consumed_envelope(
            event_id=self._ids.new_id(),
            occurred_at=occurred_at,
            user_id=conversation.user_id,
            conversation_id=conversation.id,
            model=choice.model,
            provider=choice.provider,
            input_tokens=completion.input_tokens,
            output_tokens=completion.output_tokens,
        )
        await self._publisher.publish(LLM_USAGE_TOPIC, envelope)

        return SendMessageResult(
            conversation=conversation,
            reply=conversation.messages[-1],
            model=choice.model,
            provider=choice.provider,
            input_tokens=completion.input_tokens,
            output_tokens=completion.output_tokens,
        )

    async def _complete_with_fallback(
        self,
        route: tuple[ModelChoice, ...],
        prompt: list[ChatMessage],
    ) -> tuple[Completion, ModelChoice]:
        """Try each model in the fallback chain through retry + circuit breaker."""
        last_error: Exception | None = None
        for choice in route:
            model = choice.model
            try:
                completion = await retry_with_backoff(
                    lambda m=model: self._breaker.call(lambda: self._llm.complete(m, prompt)),
                    attempts=self._retry_attempts,
                    base_delay=self._retry_base_delay,
                    sleep=self._sleep,
                )
            except CircuitOpenError as error:
                # One breaker guards the whole provider: fallbacks would fail too.
                raise LLMUnavailableError("LLM provider circuit is open") from error
            except Exception as error:  # fallback chain catches broadly on purpose
                last_error = error
                continue
            return completion, choice
        raise LLMUnavailableError("all models in the fallback chain failed") from last_error
