"""System adapters for id generation."""

import uuid


class UuidGenerator:
    """Implements IdGeneratorPort with random UUID4 strings."""

    def new_id(self) -> str:
        """A fresh UUID4 as a string."""
        return str(uuid.uuid4())
