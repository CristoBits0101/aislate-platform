# Event Contracts

Contract-first event definitions shared by all services. Services never share code —
they share these schemas. Every event published to Kafka MUST validate against its
schema here.

## Envelope

All events share a common envelope (see `envelope.schema.json`):

| Field | Type | Notes |
|---|---|---|
| `eventId` | UUID | Unique per event; consumers use it for idempotency |
| `eventType` | string | e.g. `user.registered.v1` — versioned, never mutated |
| `occurredAt` | ISO-8601 UTC | Time of the domain fact, not of publishing |
| `aggregateId` | string | Id of the aggregate that emitted the event |
| `payload` | object | Event-specific body, one schema per type |

## Topics

| Topic | Producer | Consumers | Events |
|---|---|---|---|
| `user.events` | identity-service | billing-service | `user.registered.v1`, `user.deleted.v1` |
| `llm.usage` | ai-orchestrator | billing-service | `llm.tokens-consumed.v1` |
| `llm.quota` | billing-service | ai-orchestrator, gateway | `llm.quota-exceeded.v1` |
| `learning.events` | learning-service | *(future analytics)* | `learning.card-reviewed.v1` |
| `content.events` | content-service | *(future feed/notifications)* | `content.published.v1` |

`user.deleted.v1` is consumed by billing, learning and content — together they form the
choreographed **GDPR deletion saga**: identity emits the fact once, every downstream
service purges its own data idempotently.

## Rules

1. Schemas are append-only: breaking changes create a `.v2` event, never mutate `.v1`.
2. Producers publish through the **transactional outbox** — never directly from request threads.
3. Consumers are **idempotent**: they record processed `eventId`s and skip duplicates.
4. Payloads carry ids and facts, not full entities — consumers own their projections.
