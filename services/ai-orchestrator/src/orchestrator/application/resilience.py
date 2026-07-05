"""Hand-rolled resilience primitives: retry with exponential backoff and circuit breaker.

Deliberately implemented without third-party libraries — the point is to show the
mechanics. Both primitives take injectable time functions so tests are instant
and deterministic.
"""

import asyncio
import time
from collections.abc import Awaitable, Callable
from enum import StrEnum


class CircuitOpenError(Exception):
    """The circuit breaker is open: calls are rejected without touching the dependency."""


async def retry_with_backoff[T](
    operation: Callable[[], Awaitable[T]],
    *,
    attempts: int = 3,
    base_delay: float = 0.05,
    factor: float = 2.0,
    give_up_on: tuple[type[BaseException], ...] = (CircuitOpenError,),
    sleep: Callable[[float], Awaitable[None]] = asyncio.sleep,
) -> T:
    """Run `operation`, retrying failed attempts with exponential backoff.

    Delay before retry i (1-based) is `base_delay * factor ** (i - 1)`:
    0.05s, 0.1s, 0.2s, ... by default.

    Args:
        operation: zero-arg coroutine factory to execute.
        attempts: total attempts (>= 1), including the first one.
        base_delay: delay before the first retry, in seconds.
        factor: multiplier applied to the delay after each retry.
        give_up_on: exception types that must NOT be retried (an open circuit
            will not close because we hammer it).
        sleep: awaitable sleep function, injectable for tests.

    Returns:
        The first successful result.

    Raises:
        The last exception if all attempts fail, or immediately on `give_up_on`.
    """
    if attempts < 1:
        raise ValueError("attempts must be at least 1")
    delay = base_delay
    for attempt in range(1, attempts + 1):
        try:
            return await operation()
        except give_up_on:
            raise
        except Exception:
            if attempt == attempts:
                raise
            await sleep(delay)
            delay *= factor
    raise AssertionError("unreachable")  # pragma: no cover


class CircuitState(StrEnum):
    """Classic three-state circuit breaker states."""

    CLOSED = "closed"
    OPEN = "open"
    HALF_OPEN = "half_open"


class CircuitBreaker:
    """Circuit breaker guarding a single downstream dependency.

    State machine:
        CLOSED    -- `failure_threshold` consecutive failures --> OPEN
        OPEN      -- `reset_timeout` seconds elapsed --> HALF_OPEN (one trial call)
        HALF_OPEN -- trial succeeds --> CLOSED / trial fails --> OPEN

    While OPEN, `call` raises `CircuitOpenError` without invoking the operation,
    giving the dependency time to recover (fail-fast).
    """

    def __init__(
        self,
        *,
        failure_threshold: int = 5,
        reset_timeout: float = 30.0,
        now: Callable[[], float] = time.monotonic,
    ) -> None:
        if failure_threshold < 1:
            raise ValueError("failure_threshold must be at least 1")
        if reset_timeout <= 0:
            raise ValueError("reset_timeout must be strictly positive")
        self._failure_threshold = failure_threshold
        self._reset_timeout = reset_timeout
        self._now = now
        self._state = CircuitState.CLOSED
        self._consecutive_failures = 0
        self._opened_at = 0.0

    @property
    def state(self) -> CircuitState:
        """Current state (transitions to HALF_OPEN are evaluated lazily in `call`)."""
        return self._state

    async def call[T](self, operation: Callable[[], Awaitable[T]]) -> T:
        """Execute `operation` through the breaker.

        Raises:
            CircuitOpenError: if the circuit is open and the reset timeout
                has not elapsed yet.
        """
        if self._state is CircuitState.OPEN:
            if self._now() - self._opened_at < self._reset_timeout:
                raise CircuitOpenError(
                    f"circuit is open; retry after {self._reset_timeout}s cool-down"
                )
            self._state = CircuitState.HALF_OPEN
        try:
            result = await operation()
        except Exception:
            self._record_failure()
            raise
        self._record_success()
        return result

    def _record_failure(self) -> None:
        self._consecutive_failures += 1
        if (
            self._state is CircuitState.HALF_OPEN
            or self._consecutive_failures >= self._failure_threshold
        ):
            self._state = CircuitState.OPEN
            self._opened_at = self._now()

    def _record_success(self) -> None:
        self._consecutive_failures = 0
        self._state = CircuitState.CLOSED
