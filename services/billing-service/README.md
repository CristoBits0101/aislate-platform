# billing-service

Quota and usage accounting for the Aislate platform. Fully event-driven on the
write side (no write REST endpoints), with a small read API for quota status
and usage analytics.

- **Port:** 8082 (internal; exposed through the gateway under `/api/billing/**`)
- **Database:** PostgreSQL (`billing_db`), schema managed by Flyway
- **Messaging:** Kafka (`user.events`, `llm.usage` in; `llm.quota` out)
- **Contracts:** `../../contracts/events` — schemas are the only thing shared between services

## Event flow

```mermaid
flowchart LR
    subgraph producers
        IDY[identity-service]
        AIO[ai-orchestrator]
    end

    IDY -- "user.registered.v1 / user.deleted.v1" --> UE[(topic: user.events)]
    AIO -- "llm.tokens-consumed.v1" --> LU[(topic: llm.usage)]

    subgraph billing-service
        UE --> L1[UserEventsListener]
        LU --> L2[LlmUsageListener]
        L1 --> H[BillingEventHandler<br/>dispatch + optimistic-lock retry]
        L2 --> H
        H --> S[QuotaCommandService<br/>one local transaction]
        S --> PE[(processed_events)]
        S --> QA[(quota_accounts)]
        S --> UD[(usage_daily)]
        S --> OB[(outbox)]
        OB --> R[OutboxRelay<br/>@Scheduled]
    end

    R -- "llm.quota-exceeded.v1" --> LQ[(topic: llm.quota)]
    LQ --> AIO2[ai-orchestrator / gateway]

    Q[REST read API<br/>GET /api/billing/quota, /usage] --> QA
    Q --> UD
```

Everything inside `QuotaCommandService` — idempotency check, aggregate update,
projection update and outbox append — commits in **one local transaction**.
That single decision is what makes at-least-once Kafka delivery safe end to end.

## Why CQRS here (and not in identity)

The identity service is a classic request/response CRUD-ish domain: a user
registers, authenticates, updates a profile. Reads and writes have the same
shape and the same consistency needs, so a Clean Architecture with one model
is the simplest thing that works — CQRS there would be ceremony.

Billing is the opposite case, which is exactly when CQRS pays for itself:

- **Writes and reads have different shapes.** The write side thinks in one
  aggregate (`QuotaAccount`) mutated by a stream of events. The read side
  thinks in time series (`usage_daily`): per-day buckets that would be
  expensive to compute from raw events on every request.
- **Writes and reads have different sources.** Writes come from Kafka only;
  reads come from HTTP only. Splitting the service into `command/` and
  `query/` slices makes that boundary physical.
- **Different scaling pressure.** Usage events are high-volume and bursty;
  dashboard reads are low-volume. The projection absorbs the write volume into
  cheap aggregated rows.

Deliberate non-dogmatic choice: `GET /quota/{userId}` reads the write table
directly. It is a single-row lookup by unique key, so a dedicated read
projection would add replication lag for zero query-cost benefit. CQRS means
separate models *where reads need a different shape*, not a copy of every table.

## Patterns

| Pattern | Where | Why |
|---|---|---|
| **CQRS (vertical slices)** | `command/` vs `query/` packages | Different shapes, sources and scaling for writes vs reads (see above) |
| **Idempotent Consumer** | `processed_events` table, checked in `QuotaCommandService` | Kafka is at-least-once; a redelivered `eventId` is skipped, and the PK constraint kills concurrent duplicates |
| **Transactional Outbox** | `outbox` table + `OutboxRelay` | `llm.quota-exceeded.v1` is committed with the state change and published asynchronously; no dual-write problem, no events from rolled-back transactions. Same pattern as identity |
| **Optimistic Locking + retry** | `@Version` on `quota_accounts`, retry loop in `BillingEventHandler` | Concurrent usage events for one user conflict instead of losing updates; 3 attempts, then Kafka redelivery (safe because idempotent) |
| **Projection** | `usage_daily`, updated in the same transaction as the aggregate | Read-optimized time series; being in the same local transaction avoids an eventual-consistency gap *inside* the service |
| **Domain events** | `QuotaAccount.consume()` raises `QuotaExceeded` | The aggregate decides *when* the business fact happens; the application layer decides *how* it leaves the service |
| **Saga step (choreography)** | `user.deleted.v1` handling | GDPR erasure: identity publishes the fact, every service owning personal data erases its share independently and idempotently. No orchestrator, no distributed transaction |

### Notes on specific decisions

- **Retry lives outside the transaction.** An optimistic-lock failure marks
  the transaction rollback-only, so each attempt must be a fresh transaction.
  The loop is in `BillingEventHandler` (non-transactional), the unit of work in
  `QuotaCommandService` (`@Transactional`).
- **Lazy provisioning.** Topics are not ordered relative to each other, so an
  `llm.tokens-consumed.v1` may arrive before `user.registered.v1` was
  processed. The handler provisions a FREE account on the fly instead of
  dropping consumption.
- **Stable outbox eventId.** The outbox row id is reused as the envelope
  `eventId` on every publish attempt, so relay retries do not create new
  identities and downstream consumers can dedupe.
- **Quota semantics.** `QuotaExceeded` fires exactly once per window, at the
  moment consumption crosses the limit; the window renews on UTC calendar
  months. Consumption is still recorded past the limit (enforcement is the
  consumer's job — the ai-orchestrator and the gateway react to the event).

## Read API

| Endpoint | Description |
|---|---|
| `GET /api/billing/quota/{userId}` | Current quota status: plan, limit, consumed, remaining, window |
| `GET /api/billing/usage/{userId}?from=&to=` | Daily usage series (ISO dates, defaults to the last 30 days, max 366 days) |

Errors use RFC 9457 Problem Details (`application/problem+json`).
Authentication is enforced at the gateway; the service is not exposed publicly.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/billing_db` | PostgreSQL JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `aislate` / `aislate` | Database credentials |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `TOPIC_USER_EVENTS` / `TOPIC_LLM_USAGE` / `TOPIC_LLM_QUOTA` | contract topic names | Topic overrides |
| `OUTBOX_POLL_INTERVAL_MS` | `1000` | Outbox relay poll interval |

## Testing

Tests never require Docker, Kafka or PostgreSQL:

- **Aggregate** (`QuotaAccountTest`): pure domain unit tests — normal
  consumption, limit crossing raises exactly one event, window renewal.
- **Handler + command service** (`BillingEventHandlerTest`,
  `QuotaCommandServiceTest`): unit tests over in-memory fakes — idempotency
  (same `eventId` twice = one application), provisioning on registration,
  outbox append on quota excess, optimistic-lock retry, GDPR erasure.
- **Projection** (`UsageDailyProjectionTest`): `@DataJpaTest` on H2 in
  PostgreSQL mode with the production Flyway migration.
- **Read API** (`BillingQueryControllerTest`): `@WebMvcTest` including the
  Problem Details error contract.
- **Outbox relay** (`OutboxRelayTest`): mocked Kafka producer — envelope
  shape, publish marking, failure leaves rows pending.

The real `@KafkaListener` classes are deliberately thin adapters
(deserialize, validate, delegate) so no broker is needed to test behavior.

```bash
./mvnw test
```

## Build & run

```bash
./mvnw spring-boot:run          # local, needs PostgreSQL and Kafka
docker build -t aislate/billing-service .
```
