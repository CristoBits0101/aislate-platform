"""Explicit mappers between use-case results and HTTP DTOs."""

from retrieval.adapters.inbound.dto import (
    IngestDocumentResponse,
    QueryHitResponse,
    QueryResponse,
)
from retrieval.application.use_cases import IngestResult, QueryHit


def to_ingest_response(result: IngestResult) -> IngestDocumentResponse:
    """Map an IngestResult to its DTO."""
    return IngestDocumentResponse(
        document_id=result.document_id,
        chunk_count=result.chunk_count,
        chunk_ids=result.chunk_ids,
    )


def to_query_response(hits: list[QueryHit]) -> QueryResponse:
    """Map query hits to the response DTO."""
    return QueryResponse(
        results=[
            QueryHitResponse(
                chunk_id=hit.chunk_id,
                document_id=hit.document_id,
                text=hit.text,
                score=hit.score,
            )
            for hit in hits
        ]
    )
