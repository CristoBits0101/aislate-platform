"""Sliding-window chunking policy over whitespace-separated words."""

from dataclasses import dataclass

from retrieval.domain.errors import InvalidChunkingConfigError


@dataclass(frozen=True, slots=True)
class SlidingWindowChunker:
    """Split text into overlapping windows of words.

    Window `i` starts at word `i * (chunk_size - overlap)` and spans up to
    `chunk_size` words, so consecutive chunks share exactly `overlap` words.
    Overlap preserves context at chunk boundaries, which improves recall when
    an answer straddles two chunks.

    Invariants:
        - chunk_size >= 1
        - 0 <= overlap < chunk_size (a step of zero would never terminate)
    """

    chunk_size: int
    overlap: int

    def __post_init__(self) -> None:
        if self.chunk_size < 1:
            raise InvalidChunkingConfigError("chunk_size must be at least 1")
        if self.overlap < 0 or self.overlap >= self.chunk_size:
            raise InvalidChunkingConfigError("overlap must satisfy 0 <= overlap < chunk_size")

    def split(self, text: str) -> list[str]:
        """Return the list of chunk texts. Empty/blank input yields no chunks."""
        words = text.split()
        if not words:
            return []
        step = self.chunk_size - self.overlap
        chunks: list[str] = []
        for start in range(0, len(words), step):
            window = words[start : start + self.chunk_size]
            chunks.append(" ".join(window))
            if start + self.chunk_size >= len(words):
                break  # the last full-or-partial window already covered the tail
        return chunks
