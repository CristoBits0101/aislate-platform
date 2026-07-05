"""Domain errors: every business rule violation has an explicit, typed error."""


class DomainError(Exception):
    """Base class for all domain rule violations."""


class InvalidMessageError(DomainError):
    """A message breaks a structural invariant (empty content, negative tokens)."""


class InvalidTurnError(DomainError):
    """Message authors must strictly alternate USER -> ASSISTANT -> USER."""


class ConversationArchivedError(DomainError):
    """An archived conversation can never accept new messages or be re-archived."""


class InvalidTokenBudgetError(DomainError):
    """A token budget breaks a structural invariant (non-positive limit, negative consume)."""


class TokenBudgetExceededError(DomainError):
    """The conversation token budget is exhausted; no further completions allowed."""
