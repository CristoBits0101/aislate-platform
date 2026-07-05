"""In-memory vector store: linear cosine scan, the default index for v1."""

from collections.abc import Sequence

from retrieval.application.ports import ScoredChunk, VectorRecord
from retrieval.domain.scoring import cosine_similarity


class InMemoryVectorStore:
    """Implements VectorStorePort with a dict per collection and brute-force search.

    Complexity: `search` is O(n * d + n log n) for n stored vectors of
    dimension d (one cosine per record plus a sort). That is perfectly fine
    up to roughly 10^5 vectors. Beyond that, swap this adapter for:
        - pgvector (exact or IVFFlat) when you already run Postgres, or
        - an HNSW index (e.g. Qdrant) for approximate sub-linear search
          at the cost of recall and operational surface.
    The port stays identical either way — that is the point of the hexagon.
    """

    def __init__(self) -> None:
        self._collections: dict[str, dict[str, VectorRecord]] = {}

    async def upsert(self, collection_id: str, records: Sequence[VectorRecord]) -> None:
        """Insert or replace records keyed by chunk_id."""
        collection = self._collections.setdefault(collection_id, {})
        for record in records:
            collection[record.chunk_id] = record

    async def search(
        self, collection_id: str, vector: Sequence[float], k: int
    ) -> list[ScoredChunk]:
        """Top-k by cosine similarity, best first. Unknown collections are empty."""
        collection = self._collections.get(collection_id, {})
        scored = [
            ScoredChunk(record=record, score=cosine_similarity(vector, record.vector))
            for record in collection.values()
        ]
        scored.sort(key=lambda hit: hit.score, reverse=True)
        return scored[:k]
