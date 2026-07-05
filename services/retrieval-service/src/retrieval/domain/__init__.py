"""Domain layer: chunking policy and scoring algorithms, pure Python."""

from retrieval.domain.chunking import SlidingWindowChunker
from retrieval.domain.errors import (
    DimensionMismatchError,
    DomainError,
    InvalidChunkingConfigError,
    InvalidScoringParameterError,
)
from retrieval.domain.models import Chunk, Document
from retrieval.domain.scoring import cosine_similarity, mmr_rerank

__all__ = [
    "Chunk",
    "DimensionMismatchError",
    "Document",
    "DomainError",
    "InvalidChunkingConfigError",
    "InvalidScoringParameterError",
    "SlidingWindowChunker",
    "cosine_similarity",
    "mmr_rerank",
]
