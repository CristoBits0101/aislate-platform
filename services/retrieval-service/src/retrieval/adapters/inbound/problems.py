"""Domain error -> RFC 9457 Problem Details (application/problem+json)."""

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from retrieval.domain.errors import (
    DimensionMismatchError,
    InvalidChunkingConfigError,
    InvalidScoringParameterError,
)

PROBLEM_TYPE_BASE = "https://aislate.dev/problems"

_PROBLEM_MAP: list[tuple[type[Exception], int, str, str]] = [
    (InvalidChunkingConfigError, 422, "Invalid Chunking Configuration", "invalid-chunking"),
    (InvalidScoringParameterError, 422, "Invalid Scoring Parameter", "invalid-scoring"),
    (DimensionMismatchError, 409, "Embedding Dimension Mismatch", "dimension-mismatch"),
]


def register_problem_handlers(app: FastAPI) -> None:
    """Register one problem+json handler per known domain error."""
    for exc_type, status, title, slug in _PROBLEM_MAP:

        def handler(
            request: Request,
            exc: Exception,
            status: int = status,
            title: str = title,
            slug: str = slug,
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

        app.add_exception_handler(exc_type, handler)
