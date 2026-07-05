"""Deterministic hashing embedder: the default adapter for development and tests."""

import hashlib
import math
from collections.abc import Sequence


class HashingEmbedder:
    """Implements EmbedderPort with the hashing trick — zero external dependencies.

    Each text becomes a bag-of-words vector of fixed dimension:
        1. lowercase and split on whitespace
        2. each word is hashed (SHA-256, stable across processes — unlike
           built-in `hash()`, which is randomized per interpreter) to a
           bucket in [0, dim)
        3. bucket counts are L2-normalized, so cosine similarity behaves
           like a proper bag-of-words overlap measure

    Not semantically smart (no synonyms), but fully deterministic: perfect
    for tests and demos. Swap for a real embedding model in production.
    """

    def __init__(self, dim: int = 256) -> None:
        if dim < 1:
            raise ValueError("embedding dimension must be at least 1")
        self._dim = dim

    async def embed(self, texts: Sequence[str]) -> list[list[float]]:
        """Embed a batch of texts deterministically."""
        return [self._embed_one(text) for text in texts]

    def _embed_one(self, text: str) -> list[float]:
        vector = [0.0] * self._dim
        for word in text.lower().split():
            vector[self._bucket(word)] += 1.0
        norm = math.sqrt(sum(component * component for component in vector))
        if norm == 0.0:
            return vector
        return [component / norm for component in vector]

    def _bucket(self, word: str) -> int:
        digest = hashlib.sha256(word.encode("utf-8")).digest()
        return int.from_bytes(digest[:8], "big") % self._dim
