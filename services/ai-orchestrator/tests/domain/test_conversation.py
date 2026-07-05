"""Conversation aggregate invariants."""

import pytest

from orchestrator.domain.conversation import Conversation, ConversationStatus
from orchestrator.domain.errors import (
    ConversationArchivedError,
    InvalidTurnError,
    TokenBudgetExceededError,
)
from orchestrator.domain.message import Message, MessageAuthor
from orchestrator.domain.token_budget import TokenBudget


def make_conversation(limit: int = 100) -> Conversation:
    return Conversation(id="c-1", user_id="u-1", budget=TokenBudget(limit=limit))


def user(content: str = "hi", tokens: int = 1) -> Message:
    return Message(MessageAuthor.USER, content, tokens)


def assistant(content: str = "hello", tokens: int = 1) -> Message:
    return Message(MessageAuthor.ASSISTANT, content, tokens)


def test_record_exchange_appends_alternating_messages_and_consumes_budget():
    conversation = make_conversation(limit=10)

    conversation.record_exchange(user(tokens=3), assistant(tokens=4))

    assert [m.author for m in conversation.messages] == [
        MessageAuthor.USER,
        MessageAuthor.ASSISTANT,
    ]
    assert conversation.budget.consumed == 7


def test_archived_conversation_rejects_new_messages():
    conversation = make_conversation()
    conversation.archive()

    assert conversation.status is ConversationStatus.ARCHIVED
    with pytest.raises(ConversationArchivedError):
        conversation.record_exchange(user(), assistant())


def test_archiving_twice_is_a_conflict():
    conversation = make_conversation()
    conversation.archive()

    with pytest.raises(ConversationArchivedError):
        conversation.archive()


def test_exchange_must_be_user_then_assistant():
    conversation = make_conversation()

    with pytest.raises(InvalidTurnError):
        conversation.record_exchange(assistant(), assistant())
    with pytest.raises(InvalidTurnError):
        conversation.record_exchange(user(), user())


def test_budget_overrun_leaves_conversation_untouched():
    conversation = make_conversation(limit=5)

    with pytest.raises(TokenBudgetExceededError):
        conversation.record_exchange(user(tokens=3), assistant(tokens=4))

    assert conversation.messages == []
    assert conversation.budget.consumed == 0
