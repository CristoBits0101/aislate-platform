"""Core domain models: documents and their chunks."""

from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class Document:
    """A raw document submitted for ingestion into a collection."""

    id: str
    collection_id: str
    text: str


@dataclass(frozen=True, slots=True)
class Chunk:
    """A contiguous window of a document, the unit of indexing and retrieval."""

    id: str
    document_id: str
    index: int
    text: str
