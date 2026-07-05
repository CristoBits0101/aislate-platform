"""Service settings, loaded from environment variables with the RETRIEVAL_ prefix."""

from typing import Literal

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """All tunables of the service. Every field maps to RETRIEVAL_<FIELD_NAME>."""

    model_config = SettingsConfigDict(env_prefix="RETRIEVAL_")

    # HTTP server
    host: str = "0.0.0.0"  # bound behind the API gateway
    port: int = 8001

    # Embedder selection
    embedder: Literal["hashing", "ollama"] = "hashing"
    embedding_dim: int = 256  # hashing embedder only
    ollama_url: str = "http://localhost:11434"
    ollama_embed_model: str = "nomic-embed-text"
    ollama_timeout_seconds: float = 60.0

    # Chunking policy
    chunk_size: int = 128
    chunk_overlap: int = 32
