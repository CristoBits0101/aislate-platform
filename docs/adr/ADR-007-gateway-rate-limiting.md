# ADR-007: Token-bucket rate limiting at the gateway, backed by Redis

**Status:** Accepted · **Date:** 2026-07-04

## Context

LLM endpoints are expensive (money and latency) and the first thing an abusive client
hits. Per-service rate limiting duplicates logic and lets unauthenticated floods
reach service instances.

## Decision

- Rate limiting happens **once, at the gateway**, with Spring Cloud Gateway's
  `RequestRateLimiter` + `RedisRateLimiter` (token bucket: `replenishRate` sustained
  rps, `burstCapacity` peak).
- Key resolution: JWT `sub` when authenticated, client IP otherwise.
- Budgets per route class: strict on `/api/ai/**` (LLM cost), generous on reads.
- Redis keeps the buckets so limits hold across gateway replicas.
- HTTP 429 with `Retry-After`; the bucket parameters are configuration, not code.

Quota (monthly tokens, billing-service) is a different concern from rate (rps):
rate protects infrastructure, quota enforces the business plan. Both exist.

## Consequences

- (+) One choke point, horizontally consistent, cheap to tune per route.
- (−) Redis becomes availability-critical for the edge → fail-open vs fail-closed is
  an explicit choice (dev: fail-open; production recommendation: fail-closed for
  `/api/ai/**`, fail-open elsewhere).
