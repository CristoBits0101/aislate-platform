"""Service settings, loaded from environment variables with the ORCHESTRATOR_ prefix."""

from typing import Literal

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """All tunables of the service. Every field maps to ORCHESTRATOR_<FIELD_NAME>."""

    model_config = SettingsConfigDict(env_prefix="ORCHESTRATOR_")

    # HTTP server
    host: str = "0.0.0.0"  # bound behind the API gateway
    port: int = 8000

    # LLM provider selection
    llm_provider: Literal["echo", "ollama"] = "echo"
    ollama_url: str = "http://localhost:11434"
    ollama_timeout_seconds: float = 60.0

    # Model routing (Strategy inputs)
    small_model: str = "echo-small"
    large_model: str = "echo-large"
    short_prompt_max_words: int = 64

    # Conversation defaults
    default_token_budget: int = 4096

    # Resilience
    retry_attempts: int = 3
    retry_base_delay_seconds: float = 0.05
    breaker_failure_threshold: int = 5
    breaker_reset_timeout_seconds: float = 30.0

    # Usage events
    usage_publisher: Literal["logging", "kafka"] = "logging"
    kafka_bootstrap_servers: str = "localhost:9092"
