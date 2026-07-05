"""Use cases: ingestion (chunk -> embed -> upsert) and querying (embed -> top-k -> MMR)."""

from dataclasses import dataclass

from retrieval.application.ports import EmbedderPort, IdGeneratorPort, VectorRecord, VectorStorePort
from retrieval.domain.chunking import SlidingWindowChunker
from retrieval.domain.models import Chunk, Document
from retrieval.domain.scoring import mmr_rerank

# Oversampling factor: MMR needs a wider candidate pool than k to have
# something to diversify with.
MMR_CANDIDATE_MULTIPLIER = 4


@dataclass(frozen=True, slots=True)
class IngestResult:
    """Outcome of ingesting one document."""

    document_id: str
    chunk_ids: list[str]

    @property
    def chunk_count(self) -> int:
        """Number of chunks produced."""
        return len(self.chunk_ids)


@dataclass(frozen=True, slots=True)
class QueryHit:
    """One retrieved chunk with its relevance score (cosine similarity)."""

    chunk_id: str
    document_id: str
    text: str
    score: float


class IngestDocument:
    """Chunk a document, embed every chunk and upsert into the vector store."""

    def __init__(
        self,
        embedder: EmbedderPort,
        store: VectorStorePort,
        chunker: SlidingWindowChunker,
        id_generator: IdGeneratorPort,
    ) -> None:
        self._embedder = embedder
        self._store = store
        self._chunker = chunker
        self._ids = id_generator

    async def execute(
        self, collection_id: str, text: str, document_id: str | None = None
    ) -> IngestResult:
        """Ingest one document; returns the ids of the chunks created."""
        document = Document(
            id=document_id or self._ids.new_id(),
            collection_id=collection_id,
            text=text,
        )
        chunks = [
            Chunk(id=f"{document.id}:{index}", document_id=document.id, index=index, text=chunk)
            for index, chunk in enumerate(self._chunker.split(document.text))
        ]
        if not chunks:
            return IngestResult(document_id=document.id, chunk_ids=[])
        vectors = await self._embedder.embed([chunk.text for chunk in chunks])
        await self._store.upsert(
            collection_id,
            [
                VectorRecord(
                    chunk_id=chunk.id,
                    document_id=chunk.document_id,
                    text=chunk.text,
                    vector=tuple(vector),
                )
                for chunk, vector in zip(chunks, vectors, strict=True)
            ],
        )
        return IngestResult(document_id=document.id, chunk_ids=[chunk.id for chunk in chunks])


class QueryCollection:
    """Embed the query, take top-k by cosine, optionally re-rank with MMR."""

    def __init__(self, embedder: EmbedderPort, store: VectorStorePort) -> None:
        self._embedder = embedder
        self._store = store

    async def execute(
        self,
        collection_id: str,
        text: str,
        *,
        k: int = 5,
        use_mmr: bool = False,
        mmr_lambda: float = 0.5,
    ) -> list[QueryHit]:
        """Return up to k hits, best first."""
        [query_vector] = await self._embedder.embed([text])
        fetch_k = k * MMR_CANDIDATE_MULTIPLIER if use_mmr else k
        scored = await self._store.search(collection_id, query_vector, fetch_k)
        if use_mmr and scored:
            order = mmr_rerank(
                query_vector,
                [hit.record.vector for hit in scored],
                k=k,
                lambda_=mmr_lambda,
            )
            scored = [scored[i] for i in order]
        return [
            QueryHit(
                chunk_id=hit.record.chunk_id,
                document_id=hit.record.document_id,
                text=hit.record.text,
                score=hit.score,
            )
            for hit in scored[:k]
        ]
