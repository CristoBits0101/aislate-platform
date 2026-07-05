# ADR-003: Event-driven integration over Kafka with transactional outbox

**Status:** Accepted · **Date:** 2026-07-04

## Context

Services need to react to facts in other services (user registered → provision quota;
tokens consumed → update usage). Synchronous call chains couple availability
(gateway → A → B → C fails if any link fails) and create distributed transactions.

## Decision

1. Services integrate through **events on Kafka**, never by reading each other's
   databases and never through synchronous chains for state changes.
2. Producers write events to an **outbox table in the same local transaction** as the
   state change; a polling relay publishes them to Kafka afterwards. This removes the
   dual-write problem (DB commit + broker publish are never atomic).
3. Consumers are **idempotent** (processed `eventId` table) because the outbox gives
   at-least-once delivery.
4. Contracts are schema-first and versioned in `/contracts/events` (`*.v1`, append-only).

Why Kafka over RabbitMQ: replayable log semantics (rebuild projections), consumer
groups per service, and ordering per key (userId) — all load-bearing for CQRS
projections in billing.

## Consequences

- (+) No 2PC anywhere; each service owns exactly one transactional boundary.
- (+) Eventual consistency is explicit and testable (idempotent handlers as pure units).
- (−) Read-your-writes across services is not guaranteed; UIs must tolerate lag.
- (−) Operational surface: Kafka in dev via Docker Compose (KRaft single node).
