# ADR-004: Deliberate architectural range per service

**Status:** Accepted · **Date:** 2026-07-04

## Context

All services could share one internal architecture. But different problems have
different shapes, and this platform is also a deliberate exercise in range: it should
demonstrate *judgement about when each style pays off*, not loyalty to one style.

## Decision

- **identity-service — Clean Architecture.** Rich invariants (credential lifecycle,
  status transitions) and a security-critical domain deserve a pure domain core with
  ports; frameworks stay at the edges.
- **billing-service — CQRS.** The write side (quota enforcement under concurrency,
  optimistic locking) and the read side (usage dashboards) have opposite shapes.
  Projections are rebuilt from events; `usage_stats` is derived state, not a table
  maintained by hand.
- **learning-service — Clean Architecture.** The SM-2 scheduling algorithm is pure
  domain logic that must be testable without any framework — same discipline as identity.
- **content-service — Vertical Slice Architecture.** Mostly-CRUD capabilities
  (templates, publications, social posts) gain nothing from horizontal layers;
  slicing by feature keeps every change local to one package. Shows we do not
  over-architect simple domains.
- **Python services — Hexagonal (ports & adapters).** LLM providers, vector stores
  and event buses are volatile dependencies; swapping adapters (echo ↔ ollama ↔ SaaS)
  via composition root is the core requirement.
- **Gateway — configuration over code.** Routing, rate limiting and resilience are
  declared, not programmed, unless a filter genuinely needs logic.

## Consequences

- (+) Each style is applied where its cost is justified — and we can defend why.
- (−) Contributors must context-switch between styles; each service README carries
  its own architecture diagram to compensate.
