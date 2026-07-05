"""Explicit mappers between domain objects and HTTP DTOs (no magic serialization)."""

from orchestrator.adapters.inbound.dto import (
    ConversationResponse,
    MessageResponse,
    SendMessageResponse,
    TokenBudgetResponse,
)
from orchestrator.application.use_cases import SendMessageResult
from orchestrator.domain.conversation import Conversation
from orchestrator.domain.message import Message
from orchestrator.domain.token_budget import TokenBudget


def to_budget_response(budget: TokenBudget) -> TokenBudgetResponse:
    """Map the TokenBudget value object to its DTO."""
    return TokenBudgetResponse(
        limit=budget.limit,
        consumed=budget.consumed,
        remaining=budget.remaining,
    )


def to_message_response(message: Message) -> MessageResponse:
    """Map a Message entity to its DTO."""
    return MessageResponse(
        author=message.author.value,
        content=message.content,
        token_count=message.token_count,
    )


def to_conversation_response(conversation: Conversation) -> ConversationResponse:
    """Map the Conversation aggregate to its DTO."""
    return ConversationResponse(
        conversation_id=conversation.id,
        user_id=conversation.user_id,
        status=conversation.status.value,
        token_budget=to_budget_response(conversation.budget),
        messages=[to_message_response(message) for message in conversation.messages],
    )


def to_send_message_response(result: SendMessageResult) -> SendMessageResponse:
    """Map a SendMessage use-case result to its DTO."""
    return SendMessageResponse(
        conversation_id=result.conversation.id,
        reply=to_message_response(result.reply),
        model=result.model,
        provider=result.provider,
        input_tokens=result.input_tokens,
        output_tokens=result.output_tokens,
    )
