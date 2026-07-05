# AIslate Platform

Polyglot, event-driven backend for AIslate — an AI assistant and tools platform.
Built as a production-grade system with an explicit engineering bar: every
architectural decision is recorded as an ADR and every pattern is implemented,
not name-dropped.

```text
                                 ┌───────────────────────┐
                     ┌──────────►│  identity-service     │──► identity_db (PostgreSQL)
                     │   :8081   │  Java · Clean Arch    │──► outbox ───┐
┌──────────┐   ┌─────┴────┐      └───────────────────────┘              │
│ Next.js  │   │ gateway  │      ┌───────────────────────┐              ▼
│ frontend ├──►│ :8080    ├─────►│  billing-service      │◄─────── Kafka topics
│ + BFF    │   │ JWT·rate │:8082 │  Java · CQRS          │  user.events · llm.usage
└──────────┘   │ limiting │      └───────────────────────┘  llm.quota
               │ (Redis)  │      ┌───────────────────────┐              ▲
               └─────┬────┘      │  ai-orchestrator      │──► outbox ───┘ 
                     │   :8000   │  Python · Hexagonal   │
                     ├──────────►│  LLM routing/agents   │
                     │           └──────────┬────────────┘
                     │   :8001   ┌──────────▼────────────┐
                     └──────────►│  retrieval-service    │──► ai_db (pgvector)
                                 │  Python · Hexagonal   │
                                 └───────────────────────┘
```

## Services

| Service | Stack | Internal architecture | Highlights |
|---|---|---|---|
| [gateway](gateway/) | Spring Cloud Gateway | Config-first | JWT validation (JWKS), token-bucket rate limiting on Redis, circuit breaker, CORS |
| [identity-service](services/identity-service/) | Java 17 · Spring Boot | **Clean Architecture** | Aggregate + VOs + domain events, RS256 + JWKS, rotating hashed refresh tokens, transactional outbox |
| [billing-service](services/billing-service/) | Java 17 · Spring Boot | **CQRS** | Idempotent Kafka consumers, quota aggregate with optimistic locking, event-sourced usage projection |
| [learning-service](services/learning-service/) | Java 17 · Spring Boot | **Clean Architecture** | SuperMemo-2 spaced-repetition algorithm as pure domain, persistent priority queue of due cards, GDPR consumer |
| [content-service](services/content-service/) | Java 17 · Spring Boot | **Vertical Slice** | State-pattern content lifecycle (draft→published→archived), keyset pagination, GDPR consumer |
| [ai-orchestrator](services/ai-orchestrator/) | Python 3.13 · FastAPI | **Hexagonal** | Strategy-based model routing, hand-rolled circuit breaker + retry/backoff, swappable LLM adapters |
| [retrieval-service](services/retrieval-service/) | Python 3.13 · FastAPI | **Hexagonal** | Sliding-window chunking, cosine + **MMR re-ranking implemented from scratch**, swappable embedder/vector store |

The **GDPR deletion saga** is choreographed across services: identity emits
`user.deleted.v1` once; billing, learning and content each purge their own data with
idempotent consumers. The platform is being adopted by the AIslate Next.js frontend
through a strangler-fig migration (see [ADR-001](docs/adr/ADR-001-strangler-migration.md)).

## Why these choices — the ADRs

| ADR | Decision |
|---|---|
| [001](docs/adr/ADR-001-strangler-migration.md) | Strangler-fig migration; Next.js stays as frontend + BFF |
| [002](docs/adr/ADR-002-service-boundaries.md) | Six services and a gateway — every boundary defended, sprawl rejected |
| [003](docs/adr/ADR-003-kafka-and-outbox.md) | Kafka + transactional outbox; idempotent consumers; no 2PC |
| [004](docs/adr/ADR-004-architectural-range.md) | Clean Arch vs CQRS vs Hexagonal — style follows problem shape |
| [005](docs/adr/ADR-005-jwt-rs256-jwks.md) | RS256 + JWKS; rotating hashed refresh tokens |
| [006](docs/adr/ADR-006-database-per-service.md) | Database per service; pgvector inside PostgreSQL |
| [007](docs/adr/ADR-007-gateway-rate-limiting.md) | Token-bucket rate limiting at the edge, quota ≠ rate |

Event contracts are schema-first and versioned in [`contracts/events`](contracts/events/).

## Quickstart

```bash
# 1. Infrastructure only (PostgreSQL + Redis + Kafka)
docker compose up -d

# 2. Run any service locally against it, e.g.
cd services/identity-service && ./mvnw spring-boot:run
cd services/ai-orchestrator && uvicorn orchestrator.main:app --port 8000

# Or everything containerized
docker compose --profile services up -d --build
```

Every service's tests run **without Docker** (H2 / in-memory adapters):

```bash
cd services/identity-service && ./mvnw test
cd services/ai-orchestrator && pytest
```

## Pattern index

Where to find each pattern actually implemented:

- **Transactional Outbox + polling relay** — `identity-service` and `billing-service`, `adapter/out/outbox`
- **Idempotent consumer** — `billing-service` (`processed_events` guard)
- **CQRS projection** — `billing-service` query side (`usage_daily`)
- **Aggregate root / Value object / Domain event / Factory** — `identity-service` `domain/`
- **Ports & adapters (Protocol-based)** — both Python services
- **Strategy** — model routing policy (`ai-orchestrator/domain`), password policy (`identity-service`)
- **Circuit breaker + retry with exponential backoff (from scratch)** — `ai-orchestrator/application/resilience.py`
- **Token-bucket rate limiting** — `gateway` (RedisRateLimiter)
- **MMR re-ranking + cosine similarity (from scratch)** — `retrieval-service/domain`
- **Optimistic locking** — `billing-service` quota aggregate, `identity-service` user entity
- **SM-2 spaced repetition (from scratch)** — `learning-service/domain/scheduling`
- **State pattern** — `content-service` content lifecycle transitions
- **Keyset pagination** — `content-service` social feed
- **Choreographed saga (GDPR erasure)** — `user.deleted.v1` consumed by billing, learning and content
- **Problem Details (RFC 7807)** — all HTTP error responses, every service

## License

[MIT](LICENSE) - use it, learn from it, build on it.
