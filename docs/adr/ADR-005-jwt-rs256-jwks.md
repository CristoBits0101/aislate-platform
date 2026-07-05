# ADR-005: RS256 JWTs issued by identity, validated at the edge via JWKS

**Status:** Accepted · **Date:** 2026-07-04

## Context

With HS256 (shared secret), every service that validates tokens can also *mint* them —
one leaked secret compromises the whole platform. Services should validate without
being able to sign.

## Decision

- identity-service signs access tokens with **RS256** (private key only there) and
  exposes the public key at `/.well-known/jwks.json`.
- The **gateway** validates signatures against that JWKS endpoint and forwards the
  JWT downstream; internal services trust the gateway boundary and read identity
  claims from the token (`sub`, `roles`) or the `X-User-Id` header it derives.
- Access tokens live 15 minutes. **Refresh tokens are opaque, stored hashed
  (SHA-256), and rotated on every use** — a stolen refresh token dies on first reuse.

## Consequences

- (+) Key rotation = publish new key in JWKS, retire old `kid` after TTL.
- (+) Asymmetric signing is the standard choice for multi-service token validation.
- (−) Slightly more setup than HS256 (keypair management in dev).
