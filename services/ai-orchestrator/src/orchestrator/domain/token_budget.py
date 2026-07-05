"""TokenBudget value object: a hard cap on tokens a conversation may consume."""

from dataclasses import dataclass

from orchestrator.domain.errors import InvalidTokenBudgetError, TokenBudgetExceededError


@dataclass(frozen=True, slots=True)
class TokenBudget:
    """Immutable token budget. Consuming returns a new instance (value object semantics).

    Invariants:
        - limit is strictly positive
        - 0 <= consumed <= limit
    """

    limit: int
    consumed: int = 0

    def __post_init__(self) -> None:
        if self.limit <= 0:
            raise InvalidTokenBudgetError("budget limit must be strictly positive")
        if self.consumed < 0 or self.consumed > self.limit:
            raise InvalidTokenBudgetError("consumed must be between 0 and limit")

    @property
    def remaining(self) -> int:
        """Tokens still available before the budget is exhausted."""
        return self.limit - self.consumed

    @property
    def exhausted(self) -> bool:
        """True when no tokens remain."""
        return self.remaining <= 0

    def consume(self, tokens: int) -> "TokenBudget":
        """Return a new budget with `tokens` consumed.

        Raises:
            InvalidTokenBudgetError: if `tokens` is negative.
            TokenBudgetExceededError: if `tokens` exceeds the remaining budget.
        """
        if tokens < 0:
            raise InvalidTokenBudgetError("cannot consume a negative amount of tokens")
        if tokens > self.remaining:
            raise TokenBudgetExceededError(
                f"budget exhausted: tried to consume {tokens} tokens "
                f"but only {self.remaining} remain of {self.limit}"
            )
        return TokenBudget(limit=self.limit, consumed=self.consumed + tokens)
