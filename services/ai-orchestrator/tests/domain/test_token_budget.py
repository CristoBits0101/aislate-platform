"""TokenBudget invariants."""

import pytest

from orchestrator.domain.errors import InvalidTokenBudgetError, TokenBudgetExceededError
from orchestrator.domain.token_budget import TokenBudget


def test_consume_returns_new_budget_and_tracks_remaining():
    budget = TokenBudget(limit=100)

    after = budget.consume(30)

    assert after.consumed == 30
    assert after.remaining == 70
    assert budget.consumed == 0  # value object: original untouched


def test_consume_fails_when_exhausted():
    budget = TokenBudget(limit=10).consume(10)

    assert budget.exhausted
    with pytest.raises(TokenBudgetExceededError):
        budget.consume(1)


def test_consume_fails_when_amount_exceeds_remaining():
    budget = TokenBudget(limit=10).consume(8)

    with pytest.raises(TokenBudgetExceededError):
        budget.consume(3)


def test_negative_consume_is_rejected():
    with pytest.raises(InvalidTokenBudgetError):
        TokenBudget(limit=10).consume(-1)


@pytest.mark.parametrize("limit", [0, -5])
def test_non_positive_limit_is_rejected(limit):
    with pytest.raises(InvalidTokenBudgetError):
        TokenBudget(limit=limit)
