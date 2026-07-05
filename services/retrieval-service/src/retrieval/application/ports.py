"""Outbound ports (typing.Protocol) for embedding and vector storage."""

from collections.abc import Sequence
from dataclasses import dataclass
from typing import Protocol


@dataclass(frozen=True, slots=True)
class VectorRecord:
    """A chunk with its embedding, as stored in the vector index."""

    chunk_id: str
    document_id: str
    text: str
    vector: tuple[float, ...]


@dataclass(frozen=True, slots=True)
class ScoredChunk:
    """A stored record with its cosine similarity to a query."""

    record: VectorRecord
    score: float


class EmbedderPort(Protocol):
    """Port to any text-embedding backend."""

    async def embed(self, texts: Sequence[str]) -> list[list[float]]:
        """Embed a batch of texts; result order matches input order."""
        ...


class VectorStorePort(Protocol):
    """Port to any vector index supporting upsert and top-k similarity search."""

    async def upsert(self, collection_id: str, records: Sequence[VectorRecord]) -> None:
        """Insert or replace records (keyed by chunk_id) in a collection."""
        ...

    async def search(
        self, collection_id: str, vector: Sequence[float], k: int
    ) -> list[ScoredChunk]:
        """Return the top-k records by cosine similarity, best first."""
        ...


class IdGeneratorPort(Protocol):
    """Port to id generation, injectable for deterministic tests."""

    def new_id(self) -> str:
        """A new unique id (UUID string in production)."""
        ...
