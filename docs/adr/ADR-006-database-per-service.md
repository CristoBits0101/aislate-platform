# ADR-006: Database per service; pgvector for embeddings

**Status:** Accepted · **Date:** 2026-07-04

## Context

Shared databases are the number-one cause of accidental coupling between services:
schema changes ripple, transactions leak across boundaries, and ownership blurs.

## Decision

- Each service owns one database (`identity_db`, `billing_db`, `ai_db`); in dev they
  share a single PostgreSQL *instance* (cost) but isolation is enforced by discipline
  and separate credentials in production.
- **No service ever queries another service's database.** Cross-domain data arrives
  via events (local projections) or via the owning service's API.
- Embeddings live in `ai_db` with **pgvector**: relational + vector in one engine is
  operationally simpler than a dedicated vector DB until scale demands HNSW-grade
  indexes; the `VectorStorePort` abstraction keeps that migration path open.
- Redis is shared infrastructure for ephemeral state only: rate-limit buckets and
  caches — never a system of record.

## Consequences

- (+) Independent schema evolution and per-service Flyway migrations.
- (−) No cross-service joins: reporting needs projections — accepted and intended.
