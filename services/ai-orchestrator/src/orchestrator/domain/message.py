"""Message entity: an immutable unit of conversation history."""

from dataclasses import dataclass
from enum import StrEnum

from orchestrator.domain.errors import InvalidMessageError


class MessageAuthor(StrEnum):
    """Who wrote a message. Values match LLM chat roles on purpose."""

    USER = "user"
    ASSISTANT = "assistant"


@dataclass(frozen=True, slots=True)
class Message:
    """A single message inside a conversation.

    Invariants:
        - content is never blank
        - token_count is never negative
    """

    author: MessageAuthor
    content: str
    token_count: int

    def __post_init__(self) -> None:
        if not self.content.strip():
            raise InvalidMessageError("message content must not be blank")
        if self.token_count < 0:
            raise InvalidMessageError("message token_count must not be negative")
