"""Conversation aggregate root: guards every invariant of a chat session."""

from dataclasses import dataclass, field
from enum import StrEnum

from orchestrator.domain.errors import (
    ConversationArchivedError,
    InvalidTurnError,
    TokenBudgetExceededError,
)
from orchestrator.domain.message import Message, MessageAuthor
from orchestrator.domain.token_budget import TokenBudget


class ConversationStatus(StrEnum):
    """Lifecycle state of a conversation."""

    ACTIVE = "active"
    ARCHIVED = "archived"


@dataclass(slots=True)
class Conversation:
    """Aggregate root for a chat session.

    Invariants enforced here (and nowhere else):
        - an archived conversation never accepts new messages
        - authors strictly alternate: USER, ASSISTANT, USER, ...
        - the token budget is consumed atomically per exchange and never overdrawn
    """

    id: str
    user_id: str
    budget: TokenBudget
    status: ConversationStatus = ConversationStatus.ACTIVE
    messages: list[Message] = field(default_factory=list)

    def ensure_active(self) -> None:
        """Raise if the conversation is archived."""
        if self.status is ConversationStatus.ARCHIVED:
            raise ConversationArchivedError(
                f"conversation {self.id} is archived and cannot accept messages"
            )

    def ensure_user_turn(self) -> None:
        """Raise unless a USER message may be appended right now."""
        self.ensure_active()
        if self.messages and self.messages[-1].author is MessageAuthor.USER:
            raise InvalidTurnError(
                "authors must alternate: last message is already from the user"
            )

    def ensure_budget_available(self) -> None:
        """Raise if the budget is already exhausted (cheap pre-check before calling an LLM)."""
        if self.budget.exhausted:
            raise TokenBudgetExceededError(
                f"conversation {self.id} has exhausted its token budget of {self.budget.limit}"
            )

    def record_exchange(self, user_message: Message, assistant_message: Message) -> None:
        """Append a USER/ASSISTANT pair, consuming their combined token count.

        The exchange is atomic: if the budget cannot cover it, nothing is appended.
        """
        self.ensure_user_turn()
        if user_message.author is not MessageAuthor.USER:
            raise InvalidTurnError("first message of an exchange must be authored by the user")
        if assistant_message.author is not MessageAuthor.ASSISTANT:
            raise InvalidTurnError(
                "second message of an exchange must be authored by the assistant"
            )
        self.budget = self.budget.consume(
            user_message.token_count + assistant_message.token_count
        )
        self.messages.append(user_message)
        self.messages.append(assistant_message)

    def archive(self) -> None:
        """Archive the conversation. Archiving twice is a conflict."""
        self.ensure_active()
        self.status = ConversationStatus.ARCHIVED
