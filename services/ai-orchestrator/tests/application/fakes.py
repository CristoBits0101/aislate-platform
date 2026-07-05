"""Hand-written fakes for application-layer tests (no mocking library needed)."""

from collections.abc import Mapping, Sequence
from datetime import UTC, datetime

from orchestrator.application.ports import ChatMessage, Completion
from orchestrator.domain.conversation import Conversation


class FakeLLM:
    """Scriptable LLM: fails `failures_before_success` times, then succeeds."""

    def __init__(self, failures_before_success: int = 0):
        self.calls = 0
        self._failures_before_success = failures_before_success

    async def complete(self, model: str, messages: Sequence[ChatMessage]) -> Completion:
        self.calls += 1
        if self.calls <= self._failures_before_success:
            raise ConnectionError("simulated provider outage")
        return Completion(text=f"reply from {model}", input_tokens=7, output_tokens=3)


class FakeRepository:
    def __init__(self):
        self.saved: list[Conversation] = []
        self._store: dict[str, Conversation] = {}

    def seed(self, conversation: Conversation) -> None:
        self._store[conversation.id] = conversation

    async def get(self, conversation_id: str) -> Conversation | None:
        return self._store.get(conversation_id)

    async def save(self, conversation: Conversation) -> None:
        self._store[conversation.id] = conversation
        self.saved.append(conversation)


class FakePublisher:
    def __init__(self):
        self.published: list[tuple[str, Mapping[str, object]]] = []

    async def publish(self, topic: str, envelope: Mapping[str, object]) -> None:
        self.published.append((topic, envelope))


class FixedClock:
    def __init__(self, at: datetime | None = None):
        self.at = at or datetime(2026, 7, 4, 12, 0, 0, tzinfo=UTC)

    def now(self) -> datetime:
        return self.at


class SequentialIdGenerator:
    def __init__(self, prefix: str = "id"):
        self._prefix = prefix
        self._counter = 0

    def new_id(self) -> str:
        self._counter += 1
        return f"{self._prefix}-{self._counter}"


class RecordingSleep:
    """Async sleep that records requested delays instead of waiting."""

    def __init__(self):
        self.delays: list[float] = []

    async def __call__(self, delay: float) -> None:
        self.delays.append(delay)
