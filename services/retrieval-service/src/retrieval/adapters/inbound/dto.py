"""HTTP DTOs: pydantic models decoupled from the domain (mapped explicitly)."""

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class CamelModel(BaseModel):
    """Base DTO: camelCase on the wire, snake_case in Python."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class IngestDocumentRequest(CamelModel):
    """Body of POST /api/retrieval/collections/{cid}/documents."""

    text: str = Field(min_length=1)
    document_id: str | None = Field(default=None, min_length=1)


class IngestDocumentResponse(CamelModel):
    """Ingestion outcome."""

    document_id: str
    chunk_count: int
    chunk_ids: list[str]


class QueryRequest(CamelModel):
    """Body of POST /api/retrieval/collections/{cid}/query."""

    text: str = Field(min_length=1)
    k: int = Field(default=5, ge=1, le=100)
    use_mmr: bool = False
    mmr_lambda: float = Field(default=0.5, ge=0.0, le=1.0)


class QueryHitResponse(CamelModel):
    """One retrieved chunk."""

    chunk_id: str
    document_id: str
    text: str
    score: float


class QueryResponse(CamelModel):
    """Ordered retrieval results, best first."""

    results: list[QueryHitResponse]
