"""Application-level errors: failures of orchestration, not of business rules."""


class ApplicationError(Exception):
    """Base class for application-layer failures."""


class ConversationNotFoundError(ApplicationError):
    """The conversation does not exist or does not belong to the caller."""


class LLMUnavailableError(ApplicationError):
    """Every model in the fallback chain failed (or the circuit is open)."""
