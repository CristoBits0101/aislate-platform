"""build_app(): assembles the hexagon from settings (the only wiring point)."""

from collections.abc import AsyncIterator, Awaitable, Callable
from contextlib import asynccontextmanager

from fastapi import FastAPI

from orchestrator.adapters.inbound.problems import register_problem_handlers
from orchestrator.adapters.inbound.routes import create_router
from orchestrator.adapters.outbound.echo_llm import EchoLLMAdapter
from orchestrator.adapters.outbound.memory_repository import InMemoryConversationRepository
from orchestrator.adapters.outbound.ollama_llm import OllamaLLMAdapter
from orchestrator.adapters.outbound.publishers import KafkaUsagePublisher, LoggingUsagePublisher
from orchestrator.adapters.outbound.system import SystemClock, UuidGenerator
from orchestrator.application.ports import LLMProviderPort, UsageEventPublisherPort
from orchestrator.application.resilience import CircuitBreaker
from orchestrator.application.use_cases import (
    ArchiveConversation,
    GetConversation,
    SendMessage,
    StartConversation,
)
from orchestrator.composition.settings import Settings
from orchestrator.domain.routing import LengthAwareRoutingPolicy, ModelChoice


def _build_llm(
    settings: Settings,
) -> tuple[LLMProviderPort, Callable[[], Awaitable[None]] | None]:
    """Select the LLM adapter; return an optional async closer for shutdown."""
    if settings.llm_provider == "ollama":
        adapter = OllamaLLMAdapter(
            base_url=settings.ollama_url, timeout=settings.ollama_timeout_seconds
        )
        return adapter, adapter.aclose
    return EchoLLMAdapter(), None


def _build_publisher(settings: Settings) -> UsageEventPublisherPort:
    """Select the usage event publisher."""
    if settings.usage_publisher == "kafka":
        return KafkaUsagePublisher(settings.kafka_bootstrap_servers)
    return LoggingUsagePublisher()


def build_app(settings: Settings | None = None) -> FastAPI:
    """Compose the whole service and return a ready-to-serve FastAPI app."""
    settings = settings or Settings()

    llm, llm_closer = _build_llm(settings)
    publisher = _build_publisher(settings)
    repository = InMemoryConversationRepository()
    clock = SystemClock()
    id_generator = UuidGenerator()
    routing_policy = LengthAwareRoutingPolicy(
        small=ModelChoice(model=settings.small_model, provider=settings.llm_provider),
        large=ModelChoice(model=settings.large_model, provider=settings.llm_provider),
        short_prompt_max_words=settings.short_prompt_max_words,
    )
    breaker = CircuitBreaker(
        failure_threshold=settings.breaker_failure_threshold,
        reset_timeout=settings.breaker_reset_timeout_seconds,
    )

    @asynccontextmanager
    async def lifespan(_: FastAPI) -> AsyncIterator[None]:
        yield
        if llm_closer is not None:
            await llm_closer()

    app = FastAPI(
        title="AI Orchestrator",
        version="1.0.0",
        description="Routes prompts to LLMs with budgets, resilience and usage accounting.",
        lifespan=lifespan,
    )
    app.include_router(
        create_router(
            start_conversation=StartConversation(
                repository, id_generator, settings.default_token_budget
            ),
            send_message=SendMessage(
                repository=repository,
                llm=llm,
                publisher=publisher,
                clock=clock,
                id_generator=id_generator,
                routing_policy=routing_policy,
                breaker=breaker,
                retry_attempts=settings.retry_attempts,
                retry_base_delay=settings.retry_base_delay_seconds,
            ),
            get_conversation=GetConversation(repository),
            archive_conversation=ArchiveConversation(repository),
        )
    )
    register_problem_handlers(app)

    @app.get("/health", tags=["health"])
    async def health() -> dict[str, str]:
        return {"status": "ok"}

    return app
