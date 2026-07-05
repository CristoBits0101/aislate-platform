# AI Orchestrator

Conversation orchestration service: routes user prompts to the right LLM, enforces
per-conversation token budgets, survives provider outages (retry + circuit breaker)
and publishes token-usage events for billing.

## Architecture (Ports & Adapters / Hexagonal)

```
                       +-----------------------------------------------+
   HTTP (FastAPI)      |                 APPLICATION                   |     driven adapters
  +----------------+   |  +-----------------------------------------+  |   +------------------+
  | /api/ai/...    |   |  |  Use cases                              |  |   | EchoLLMAdapter   |
  | DTOs + mappers +---+->|  StartConversation   SendMessage        +--+-->| OllamaLLMAdapter |
  | Problem Details|   |  |  GetConversation     ArchiveConversation|  |   +------------------+
  +----------------+   |  +-------------------+---------------------+  |   | InMemory         |
   inbound adapter     |  | resilience.py     |  ports (Protocols)  |  |   |  ConversationRepo|
                       |  | Retry/Backoff     |  LLMProviderPort    +--+-->+------------------+
                       |  | CircuitBreaker    |  RepositoryPort     |  |   | LoggingPublisher |
                       |  +-------------------+  PublisherPort      +--+-->| KafkaPublisher*  |
                       |                         Clock/IdGenerator  |  |   +------------------+
                       |  +-----------------------------------------+  |
                       |  |                DOMAIN                   |  |   * documented stub,
                       |  |  Conversation (aggregate)  Message      |  |     needs aiokafka
                       |  |  TokenBudget (VO)                       |  |
                       |  |  ModelRoutingPolicy (Strategy)          |  |
                       |  +-----------------------------------------+  |
                       +-----------------------------------------------+
                            composition/ = the only wiring point
```

- **Domain** is pure Python: no FastAPI, no IO, no framework imports.
- **Application** defines outbound **ports as `typing.Protocol`** and orchestrates
  the domain through them.
- **Adapters** implement ports (outbound) or drive use cases (inbound).
- **Composition root** (`composition/app.py`) is the single place where adapters
  are selected from settings and wired together.

## Patterns on display

| Pattern | Where |
|---|---|
| Ports & Adapters | `application/ports.py` + `adapters/` |
| Strategy | `domain/routing.py` — `ModelRoutingPolicy` picks model/provider by prompt length and task type, with a fallback chain |
| Retry with exponential backoff | `application/resilience.py` — hand-rolled, injectable sleep |
| Circuit Breaker | `application/resilience.py` — CLOSED/OPEN/HALF_OPEN state machine, hand-rolled |
| Repository | `ConversationRepositoryPort` + `InMemoryConversationRepository` |
| DTO + explicit mappers | `adapters/inbound/dto.py` / `mappers.py` |
| Problem Details (RFC 9457) | `adapters/inbound/problems.py` |
| Contract-first events | `application/events.py` matches `contracts/events/llm.tokens-consumed.v1.schema.json` |

## API

Identity: every endpoint requires `X-User-Id`. The API gateway validates the JWT
and injects this header; this service trusts it (no token parsing here).

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/ai/conversations` | Create a conversation. Body: `{"tokenBudget": 4096}` (optional) |
| `POST` | `/api/ai/conversations/{id}/messages` | Send a message. Body: `{"content": "...", "taskType": "chat"\|"analysis"}` |
| `GET` | `/api/ai/conversations/{id}` | Fetch conversation with full history and budget |
| `POST` | `/api/ai/conversations/{id}/archive` | Archive (archived conversations reject messages) |
| `GET` | `/health` | Liveness probe |

Error responses use `application/problem+json`:
`402` budget exhausted, `404` not found / not owner, `409` archived or invalid turn,
`503` LLM unavailable (fallback chain exhausted or circuit open).

## Events

On every successful completion the service publishes `llm.tokens-consumed.v1`
to the `llm.usage` topic, wrapped in the shared envelope
(`{eventId, eventType, occurredAt, aggregateId, payload}`). In v1 the default
publisher logs the envelope; the Kafka publisher is a documented stub
(production uses a transactional outbox, see `contracts/events/README.md`).

## Run it

```bash
pip install -e .[dev]
uvicorn orchestrator.main:app --port 8000
# or: python -m orchestrator.main
```

```bash
curl -s -X POST localhost:8000/api/ai/conversations \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -H "Content-Type: application/json" -d '{}'
```

### Swap adapters via environment (prefix `ORCHESTRATOR_`)

| Variable | Values (default first) | Effect |
|---|---|---|
| `ORCHESTRATOR_LLM_PROVIDER` | `echo` \| `ollama` | Echo is deterministic (dev/tests); Ollama calls a local server |
| `ORCHESTRATOR_OLLAMA_URL` | `http://localhost:11434` | Ollama base URL |
| `ORCHESTRATOR_SMALL_MODEL` / `ORCHESTRATOR_LARGE_MODEL` | `echo-small` / `echo-large` | Models used by the routing strategy (e.g. `llama3.2:1b` / `llama3.1:8b` with Ollama) |
| `ORCHESTRATOR_USAGE_PUBLISHER` | `logging` \| `kafka` | `kafka` requires `pip install aiokafka` |
| `ORCHESTRATOR_DEFAULT_TOKEN_BUDGET` | `4096` | Budget for new conversations |
| `ORCHESTRATOR_RETRY_ATTEMPTS` / `ORCHESTRATOR_BREAKER_FAILURE_THRESHOLD` | `3` / `5` | Resilience tuning |

### Tests

```bash
pytest
```

Tests never require Docker or external services: the echo LLM adapter and the
in-memory repository make the whole stack run in-process.

### Docker

```bash
docker build -t aislate/ai-orchestrator .
docker run -p 8000:8000 aislate/ai-orchestrator
```
