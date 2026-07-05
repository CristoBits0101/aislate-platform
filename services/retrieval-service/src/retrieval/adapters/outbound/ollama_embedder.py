"""Ollama embedder: real semantic embeddings from a local Ollama server."""

from collections.abc import Sequence

import httpx


class OllamaEmbedder:
    """Implements EmbedderPort against Ollama's `/api/embed` endpoint.

    Stub status: functional but never exercised by tests (tests must not
    require external services). Select it with `RETRIEVAL_EMBEDDER=ollama`
    and pull an embedding model first, e.g. `ollama pull nomic-embed-text`.

    Note: mixing embedders in one collection breaks retrieval — vectors from
    different models (or dimensions) are not comparable.
    """

    def __init__(
        self,
        base_url: str = "http://localhost:11434",
        model: str = "nomic-embed-text",
        timeout: float = 60.0,
    ) -> None:
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout)
        self._model = model

    async def embed(self, texts: Sequence[str]) -> list[list[float]]:
        """Embed a batch of texts via Ollama."""
        response = await self._client.post(
            "/api/embed", json={"model": self._model, "input": list(texts)}
        )
        response.raise_for_status()
        embeddings: list[list[float]] = response.json()["embeddings"]
        return embeddings

    async def aclose(self) -> None:
        """Release the underlying HTTP connection pool (called on app shutdown)."""
        await self._client.aclose()
