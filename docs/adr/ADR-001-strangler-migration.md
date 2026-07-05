# ADR-001: Strangler-fig migration from the Next.js monolith

**Status:** Accepted · **Date:** 2026-07-04

## Context

AIslate is a working Next.js application (feature-first, hexagonal modules) covering
assistants, AI tools, learning games and social features. We want a polyglot backend
(Java + Python) both as a production-grade platform and as a deliberate deep dive into
of distributed-systems engineering. A full rewrite would freeze product progress for
months and is the classic failure mode of side projects.

## Decision

Migrate with the **strangler-fig pattern**: Next.js remains the frontend and BFF.
Backend capabilities are extracted service by service behind an API gateway. At the
end of every phase the whole product still works — routes not yet migrated keep
hitting Next.js API routes.

## Consequences

- (+) Product never breaks; each phase ships something demonstrable.
- (+) Next.js BFF is an established industry pattern in its own right.
- (−) Temporary duplication (some logic exists in TS and Java/Python during a phase).
- (−) Requires discipline: a phase is done only when the old code path is deleted.
