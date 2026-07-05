"""Domain/application error -> RFC 9457 Problem Details (application/problem+json)."""

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from orchestrator.application.errors import ConversationNotFoundError, LLMUnavailableError
from orchestrator.application.resilience import CircuitOpenError
from orchestrator.domain.errors import (
    ConversationArchivedError,
    InvalidMessageError,
    InvalidTokenBudgetError,
    InvalidTurnError,
    TokenBudgetExceededError,
)

PROBLEM_TYPE_BASE = "https://aislate.dev/problems"

_PROBLEM_MAP: list[tuple[type[Exception], int, str, str]] = [
    (ConversationNotFoundError, 404, "Conversation Not Found", "conversation-not-found"),
    (ConversationArchivedError, 409, "Conversation Archived", "conversation-archived"),
    (InvalidTurnError, 409, "Invalid Message Turn", "invalid-turn"),
    (TokenBudgetExceededError, 402, "Token Budget Exceeded", "token-budget-exceeded"),
    (InvalidTokenBudgetError, 422, "Invalid Token Budget", "invalid-token-budget"),
    (InvalidMessageError, 422, "Invalid Message", "invalid-message"),
    (LLMUnavailableError, 503, "LLM Provider Unavailable", "llm-unavailable"),
    (CircuitOpenError, 503, "LLM Provider Unavailable", "llm-circuit-open"),
]


def _problem_response(
    request: Request, exc: Exception, status: int, title: str, slug: str
) -> JSONResponse:
    return JSONResponse(
        status_code=status,
        media_type="application/problem+json",
        content={
            "type": f"{PROBLEM_TYPE_BASE}/{slug}",
            "title": title,
            "status": status,
            "detail": str(exc),
            "instance": request.url.path,
        },
    )


def register_problem_handlers(app: FastAPI) -> None:
    """Register one handler per known error type, most specific first."""
    for exc_type, status, title, slug in _PROBLEM_MAP:

        def handler(
            request: Request,
            exc: Exception,
            status: int = status,
            title: str = title,
            slug: str = slug,
        ) -> JSONResponse:
            return _problem_response(request, exc, status, title, slug)

        app.add_exception_handler(exc_type, handler)
