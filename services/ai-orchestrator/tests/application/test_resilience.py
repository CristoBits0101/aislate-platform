"""Retry with backoff and circuit breaker, tested in isolation."""

import asyncio

import pytest

from orchestrator.application.resilience import (
    CircuitBreaker,
    CircuitOpenError,
    CircuitState,
    retry_with_backoff,
)
from tests.application.fakes import RecordingSleep


class Flaky:
    """Callable failing a fixed number of times before succeeding."""

    def __init__(self, failures: int):
        self.calls = 0
        self._failures = failures

    async def __call__(self) -> str:
        self.calls += 1
        if self.calls <= self._failures:
            raise ConnectionError("boom")
        return "ok"


def test_retry_retries_with_exponential_backoff():
    flaky = Flaky(failures=2)
    sleep = RecordingSleep()

    result = asyncio.run(
        retry_with_backoff(flaky, attempts=3, base_delay=0.1, factor=2.0, sleep=sleep)
    )

    assert result == "ok"
    assert flaky.calls == 3
    assert sleep.delays == [0.1, 0.2]


def test_retry_raises_last_error_after_all_attempts():
    flaky = Flaky(failures=10)
    sleep = RecordingSleep()

    with pytest.raises(ConnectionError):
        asyncio.run(retry_with_backoff(flaky, attempts=3, base_delay=0.01, sleep=sleep))

    assert flaky.calls == 3


def test_retry_does_not_retry_an_open_circuit():
    async def open_circuit() -> str:
        raise CircuitOpenError("open")

    sleep = RecordingSleep()
    with pytest.raises(CircuitOpenError):
        asyncio.run(retry_with_backoff(open_circuit, attempts=5, sleep=sleep))

    assert sleep.delays == []


def test_breaker_opens_after_threshold_and_cuts_calls():
    clock = {"now": 0.0}
    breaker = CircuitBreaker(failure_threshold=3, reset_timeout=30.0, now=lambda: clock["now"])
    flaky = Flaky(failures=100)

    async def scenario() -> None:
        for _ in range(3):
            with pytest.raises(ConnectionError):
                await breaker.call(flaky)
        assert breaker.state is CircuitState.OPEN
        # circuit open: the underlying dependency must NOT be invoked
        with pytest.raises(CircuitOpenError):
            await breaker.call(flaky)

    asyncio.run(scenario())
    assert flaky.calls == 3


def test_breaker_half_opens_after_timeout_and_closes_on_success():
    clock = {"now": 0.0}
    breaker = CircuitBreaker(failure_threshold=1, reset_timeout=10.0, now=lambda: clock["now"])
    flaky = Flaky(failures=1)

    async def scenario() -> None:
        with pytest.raises(ConnectionError):
            await breaker.call(flaky)
        assert breaker.state is CircuitState.OPEN

        clock["now"] = 11.0  # cool-down elapsed -> half-open trial allowed
        result = await breaker.call(flaky)
        assert result == "ok"
        assert breaker.state is CircuitState.CLOSED

    asyncio.run(scenario())


def test_breaker_reopens_when_half_open_trial_fails():
    clock = {"now": 0.0}
    breaker = CircuitBreaker(failure_threshold=1, reset_timeout=10.0, now=lambda: clock["now"])
    flaky = Flaky(failures=100)

    async def scenario() -> None:
        with pytest.raises(ConnectionError):
            await breaker.call(flaky)
        clock["now"] = 11.0
        with pytest.raises(ConnectionError):
            await breaker.call(flaky)  # half-open trial fails
        assert breaker.state is CircuitState.OPEN
        with pytest.raises(CircuitOpenError):
            await breaker.call(flaky)

    asyncio.run(scenario())
