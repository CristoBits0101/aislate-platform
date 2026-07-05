"""SendMessage use case with fakes: events, retry and circuit breaker integration."""

import asyncio

import pytest

from orchestrator.application.errors import ConversationNotFoundError, LLMUnavailableError
from orchestrator.application.resilience import CircuitBreaker
from orchestrator.application.use_cases import SendMessage
from orchestrator.domain.conversation import Conversation
from orchestrator.domain.routing import LengthAwareRoutingPolicy, ModelChoice, TaskType
from orchestrator.domain.token_budget import TokenBudget
from tests.application.fakes import (
    FakeLLM,
    FakePublisher,
    FakeRepository,
    FixedClock,
    RecordingSleep,
    SequentialIdGenerator,
)

POLICY = LengthAwareRoutingPolicy(
    small=ModelChoice(model="mini", provider="fake"),
    large=ModelChoice(model="pro", provider="fake"),
    short_prompt_max_words=64,
)


def make_use_case(
    llm: FakeLLM,
    repository: FakeRepository,
    publisher: FakePublisher,
    *,
    retry_attempts: int = 3,
    failure_threshold: int = 5,
) -> tuple[SendMessage, RecordingSleep]:
    sleep = RecordingSleep()
    use_case = SendMessage(
        repository=repository,
        llm=llm,
        publisher=publisher,
        clock=FixedClock(),
        id_generator=SequentialIdGenerator("evt"),
        routing_policy=POLICY,
        breaker=CircuitBreaker(failure_threshold=failure_threshold, reset_timeout=30.0),
        retry_attempts=retry_attempts,
        retry_base_delay=0.1,
        sleep=sleep,
    )
    return use_case, sleep


def seed_conversation(repository: FakeRepository, limit: int = 1000) -> Conversation:
    conversation = Conversation(id="c-1", user_id="u-1", budget=TokenBudget(limit=limit))
    repository.seed(conversation)
    return conversation


def test_publishes_tokens_consumed_event_with_correct_envelope_and_payload():
    llm, repository, publisher = FakeLLM(), FakeRepository(), FakePublisher()
    use_case, _ = make_use_case(llm, repository, publisher)
    seed_conversation(repository)

    result = asyncio.run(use_case.execute("c-1", "u-1", "hello there", TaskType.CHAT))

    assert result.input_tokens == 7
    assert result.output_tokens == 3
    assert len(publisher.published) == 1
    topic, envelope = publisher.published[0]
    assert topic == "llm.usage"
    assert envelope["eventType"] == "llm.tokens-consumed.v1"
    assert envelope["eventId"] == "evt-1"
    assert envelope["aggregateId"] == "c-1"
    assert envelope["occurredAt"] == "2026-07-04T12:00:00+00:00"
    assert envelope["payload"] == {
        "userId": "u-1",
        "conversationId": "c-1",
        "model": "mini",  # short chat prompt -> small model
        "provider": "fake",
        "inputTokens": 7,
        "outputTokens": 3,
        "consumedAt": "2026-07-04T12:00:00+00:00",
    }


def test_persists_exchange_and_consumes_budget():
    llm, repository, publisher = FakeLLM(), FakeRepository(), FakePublisher()
    use_case, _ = make_use_case(llm, repository, publisher)
    seed_conversation(repository, limit=100)

    asyncio.run(use_case.execute("c-1", "u-1", "hello", TaskType.CHAT))

    assert len(repository.saved) == 1
    saved = repository.saved[0]
    assert len(saved.messages) == 2
    assert saved.budget.consumed == 10  # 7 input + 3 output


def test_retry_recovers_from_transient_failures():
    llm = FakeLLM(failures_before_success=2)
    repository, publisher = FakeRepository(), FakePublisher()
    use_case, sleep = make_use_case(llm, repository, publisher, retry_attempts=3)
    seed_conversation(repository)

    result = asyncio.run(use_case.execute("c-1", "u-1", "hello", TaskType.CHAT))

    assert result.reply.content == "reply from mini"
    assert llm.calls == 3
    assert sleep.delays == [0.1, 0.2]  # exponential backoff


def test_circuit_breaker_opens_after_failures_and_cuts_subsequent_calls():
    llm = FakeLLM(failures_before_success=10_000)
    repository, publisher = FakeRepository(), FakePublisher()
    # attempts=1 per model, threshold=2: primary + fallback failures open the circuit
    use_case, _ = make_use_case(
        llm, repository, publisher, retry_attempts=1, failure_threshold=2
    )
    seed_conversation(repository)

    with pytest.raises(LLMUnavailableError):
        asyncio.run(use_case.execute("c-1", "u-1", "hello", TaskType.CHAT))
    calls_after_first_request = llm.calls
    assert calls_after_first_request == 2

    with pytest.raises(LLMUnavailableError):
        asyncio.run(use_case.execute("c-1", "u-1", "hello again", TaskType.CHAT))

    assert llm.calls == calls_after_first_request  # circuit open: LLM never touched
    assert publisher.published == []


def test_unknown_conversation_or_wrong_owner_is_not_found():
    llm, repository, publisher = FakeLLM(), FakeRepository(), FakePublisher()
    use_case, _ = make_use_case(llm, repository, publisher)
    seed_conversation(repository)

    with pytest.raises(ConversationNotFoundError):
        asyncio.run(use_case.execute("missing", "u-1", "hi", TaskType.CHAT))
    with pytest.raises(ConversationNotFoundError):
        asyncio.run(use_case.execute("c-1", "intruder", "hi", TaskType.CHAT))
