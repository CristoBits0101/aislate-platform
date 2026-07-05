# ADR-002: Six services and a gateway — no more

**Status:** Accepted · **Date:** 2026-07-04

## Context

Microservice sprawl is the most common self-inflicted wound in service architectures.
Every service must have a defensible reason to exist separately.

## Decision

| Service | Language | Reason to exist separately |
|---|---|---|
| identity-service | Java | Security is always isolated; distinct threat model and audit needs |
| billing-service | Java | Handles encrypted API keys, quotas and money-adjacent data; different change cadence |
| content-service | Java | Content CRUD with its own lifecycle |
| learning-service | Java | Spaced-repetition scheduler; CPU/latency profile unlike CRUD |
| ai-orchestrator | Python | LLM ecosystem lives in Python; scales with model latency, not user CRUD |
| retrieval-service | Python | Embedding/vector workloads scale on memory; reuses rag-agentic-ai-toolkit |
| gateway | Java (Spring Cloud Gateway) | Single entry: authN, rate limiting, routing, resilience |

Non-AI games, admin and settings UIs stay in Next.js — not everything deserves a service.

## Consequences

- (+) Every boundary maps to a real isolation argument (security, scaling, cadence).
- (−) Honest trade-off, recorded here: for pure product economics a modular monolith
  would suffice. We choose microservices because this system is *also* the training
  ground for distributed systems — stating this openly beats pretending it was forced.
