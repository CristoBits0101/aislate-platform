"""Outbound ports: what the application needs from the outside world.

Every port is a `typing.Protocol`, so adapters need no inheritance — structural
typing keeps the domain and application layers dependency-free (Ports & Adapters).
"""

from collections.abc import Mapping, Sequence
from dataclasses import dataclass
from datetime import datetime
from typing import Protocol

from orchestrator.domain.conversation import Conversation


@dataclass(frozen=True, slots=True)
class ChatMessage:
    """Provider-agnostic chat message sent to an LLM."""

    role: str
    content: str


@dataclass(frozen=True, slots=True)
class Completion:
    """Result of one LLM call, including exact token accounting."""

    text: str
    input_tokens: int
    output_tokens: int


class LLMProviderPort(Protocol):
    """Port to any chat-completion capable LLM provider."""

    async def complete(self, model: str, messages: Sequence[ChatMessage]) -> Completion:
        """Run one completion. Raises provider-specific exceptions on failure."""
        ...


class ConversationRepositoryPort(Protocol):
    """Port to conversation persistence."""

    async def get(self, conversation_id: str) -> Conversation | None:
        """Load a conversation by id, or None if absent."""
        ...

    async def save(self, conversation: Conversation) -> None:
        """Persist the aggregate (insert or update)."""
        ...


class UsageEventPublisherPort(Protocol):
    """Port to the event bus for usage events.

    Note: production deployments publish through a transactional outbox
    (see contracts/events/README.md); adapters implementing this port directly
    against a broker are for local development.
    """

    async def publish(self, topic: str, envelope: Mapping[str, object]) -> None:
        """Publish one enveloped event to a topic."""
        ...


class ClockPort(Protocol):
    """Port to wall-clock time, injectable for deterministic tests."""

    def now(self) -> datetime:
        """Current UTC time."""
        ...


class IdGeneratorPort(Protocol):
    """Port to id generation, injectable for deterministic tests."""

    def new_id(self) -> str:
        """A new unique id (UUID string in production)."""
        ...
