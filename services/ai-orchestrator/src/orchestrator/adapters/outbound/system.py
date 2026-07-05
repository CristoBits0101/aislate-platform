"""System adapters for time and id generation (trivial, but ports keep tests deterministic)."""

import uuid
from datetime import UTC, datetime


class SystemClock:
    """Implements ClockPort with the real UTC wall clock."""

    def now(self) -> datetime:
        """Current UTC time, timezone-aware."""
        return datetime.now(UTC)


class UuidGenerator:
    """Implements IdGeneratorPort with random UUID4 strings."""

    def new_id(self) -> str:
        """A fresh UUID4 as a string."""
        return str(uuid.uuid4())
