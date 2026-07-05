"""build_app(): assembles the hexagon from settings (the only wiring point)."""

from collections.abc import AsyncIterator, Awaitable, Callable
from contextlib import asynccontextmanager

from fastapi import FastAPI

from retrieval.adapters.inbound.problems import register_problem_handlers
from retrieval.adapters.inbound.routes import create_router
from retrieval.adapters.outbound.hashing_embedder import HashingEmbedder
from retrieval.adapters.outbound.memory_vector_store import InMemoryVectorStore
from retrieval.adapters.outbound.ollama_embedder import OllamaEmbedder
from retrieval.adapters.outbound.system import UuidGenerator
from retrieval.application.ports import EmbedderPort
from retrieval.application.use_cases import IngestDocument, QueryCollection
from retrieval.composition.settings import Settings
from retrieval.domain.chunking import SlidingWindowChunker


def _build_embedder(
    settings: Settings,
) -> tuple[EmbedderPort, Callable[[], Awaitable[None]] | None]:
    """Select the embedder adapter; return an optional async closer for shutdown."""
    if settings.embedder == "ollama":
        adapter = OllamaEmbedder(
            base_url=settings.ollama_url,
            model=settings.ollama_embed_model,
            timeout=settings.ollama_timeout_seconds,
        )
        return adapter, adapter.aclose
    return HashingEmbedder(dim=settings.embedding_dim), None


def build_app(settings: Settings | None = None) -> FastAPI:
    """Compose the whole service and return a ready-to-serve FastAPI app."""
    settings = settings or Settings()

    embedder, embedder_closer = _build_embedder(settings)
    store = InMemoryVectorStore()
    chunker = SlidingWindowChunker(
        chunk_size=settings.chunk_size, overlap=settings.chunk_overlap
    )
    id_generator = UuidGenerator()

    @asynccontextmanager
    async def lifespan(_: FastAPI) -> AsyncIterator[None]:
        yield
        if embedder_closer is not None:
            await embedder_closer()

    app = FastAPI(
        title="Retrieval Service",
        version="1.0.0",
        description="Document ingestion and semantic retrieval with cosine + MMR scoring.",
        lifespan=lifespan,
    )
    app.include_router(
        create_router(
            ingest_document=IngestDocument(embedder, store, chunker, id_generator),
            query_collection=QueryCollection(embedder, store),
        )
    )
    register_problem_handlers(app)

    @app.get("/health", tags=["health"])
    async def health() -> dict[str, str]:
        return {"status": "ok"}

    return app
