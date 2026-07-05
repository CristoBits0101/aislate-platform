"""FastAPI router for the retrieval API."""

from fastapi import APIRouter

from retrieval.adapters.inbound.dto import (
    IngestDocumentRequest,
    IngestDocumentResponse,
    QueryRequest,
    QueryResponse,
)
from retrieval.adapters.inbound.mappers import to_ingest_response, to_query_response
from retrieval.application.use_cases import IngestDocument, QueryCollection


def create_router(
    *,
    ingest_document: IngestDocument,
    query_collection: QueryCollection,
) -> APIRouter:
    """Build the retrieval router with use cases injected by the composition root."""
    router = APIRouter(prefix="/api/retrieval/collections", tags=["retrieval"])

    @router.post(
        "/{collection_id}/documents", status_code=201, response_model=IngestDocumentResponse
    )
    async def ingest(
        collection_id: str, request: IngestDocumentRequest
    ) -> IngestDocumentResponse:
        result = await ingest_document.execute(collection_id, request.text, request.document_id)
        return to_ingest_response(result)

    @router.post("/{collection_id}/query", response_model=QueryResponse)
    async def query(collection_id: str, request: QueryRequest) -> QueryResponse:
        hits = await query_collection.execute(
            collection_id,
            request.text,
            k=request.k,
            use_mmr=request.use_mmr,
            mmr_lambda=request.mmr_lambda,
        )
        return to_query_response(hits)

    return router
