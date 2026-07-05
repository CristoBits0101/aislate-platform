# gateway

Single public entry point of the Aislate platform, built on Spring Cloud
Gateway (WebFlux). Everything else runs on a private network; clients — the
Next.js frontend at `http://localhost:3000` in dev — only ever talk to this
process on port **8080**.

The gateway owns the edge concerns so downstream services do not have to:
routing, JWT validation, per-user rate limiting, timeouts, retries, circuit
breaking and CORS.

## Routes

| Route id | Path predicates | Downstream (env var, dev default) | Rate limit (replenish/burst per key) | Extras |
|---|---|---|---|---|
| `identity` | `/api/auth/**`, `/api/users/**`, `/.well-known/**` | `IDENTITY_URI` → `http://localhost:8081` | 20 / 40 | `/api/auth/**` and `/.well-known/**` are public |
| `billing` | `/api/billing/**` | `BILLING_URI` → `http://localhost:8082` | 20 / 40 | |
| `ai` | `/api/ai/**` | `AI_URI` → `http://localhost:8000` | **2 / 5** (strictest) | Circuit breaker + 503 fallback, 30s response timeout |
| `retrieval` | `/api/retrieval/**` | `RETRIEVAL_URI` → `http://localhost:8001` | 10 / 20 | |

## Security

- The gateway is an **OAuth2 resource server**: it validates JWT access tokens
  against `${IDENTITY_URI}/.well-known/jwks.json`. Signature checks are local
  after the JWKS is cached — no per-request call to the identity service.
- Public: `/api/auth/**`, `/.well-known/**` (token acquisition/verification),
  plus the circuit-breaker fallback and health probes. Everything else
  requires a valid bearer token.
- The validated `Authorization: Bearer` header is **propagated unchanged**
  downstream, so services can re-verify it statelessly against the same JWKS
  (defense in depth, no shared session state).
- CORS is configured for `http://localhost:3000` inside the security chain, so
  preflight `OPTIONS` requests are answered before authorization rules apply.

## Rate limiting

`RequestRateLimiter` + `RedisRateLimiter`, which implements the **token
bucket** algorithm (see Alex Xu, *System Design Interview*, ch. 4 "Design a
Rate Limiter"): each key owns a bucket of `burstCapacity` tokens refilled at
`replenishRate` tokens/second; a request costs one token and is rejected with
`429 Too Many Requests` when the bucket is empty. Token bucket was chosen for
the same reasons the book gives — it is memory-cheap (two values per key),
allows short bursts (the burst capacity) while enforcing a sustained rate, and
is the de facto industry default.

Why it is measured **at the gateway** rather than in each service (also
straight from ch. 4's server-side vs client-side discussion):

- Client-side limits are trivially forged; server-side edge enforcement is the
  only trustworthy point.
- One shared implementation and policy instead of N per-service copies.
- Abusive traffic is rejected *before* consuming downstream CPU, DB
  connections or — worst of all — paid LLM tokens; `/api/ai/**` gets the
  strictest budget because each request there is the most expensive on the
  platform.
- Counters live in **Redis** (`REDIS_HOST`/`REDIS_PORT`, dev
  `localhost:6379`), so the limit stays global when the gateway scales
  horizontally, exactly the "counters in a centralized data store" solution
  from the book.

**Key resolution** (`PrincipalOrIpKeyResolver`): the JWT `sub` claim when
authenticated, otherwise the client IP (from `X-Forwarded-For`, trusting only
the last hop set by the load balancer). Per-user keying means a noisy user
cannot starve everyone behind the same NAT; the IP fallback still shields the
public login endpoints from brute force.

## Resilience

| Concern | Setting |
|---|---|
| Connect timeout | 2s, global |
| Response timeout | 10s global, 30s on `/api/ai/**` (LLM streaming) |
| Retry | 3 attempts, exponential backoff 50ms→500ms, **GET only** (idempotent by contract; replaying a POST could double-charge or double-create), on 5xx |
| Circuit breaker | `/api/ai/**` only (Resilience4j): count-based window of 20, opens at 50% failures, half-open after 10s |
| Fallback | Open circuit or downstream failure on the AI route returns `503` with an RFC 9457 Problem Details body and `Retry-After: 10` |

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `IDENTITY_URI` | `http://localhost:8081` | Identity service base URI (routing + JWKS) |
| `BILLING_URI` | `http://localhost:8082` | Billing service base URI |
| `AI_URI` | `http://localhost:8000` | AI orchestrator base URI |
| `RETRIEVAL_URI` | `http://localhost:8001` | Retrieval service base URI |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Rate-limiter counter store |

## Testing

No external infrastructure needed — Redis and the JWKS endpoint are contacted
lazily, not at startup:

- `GatewayApplicationTests`: boots the full context and asserts the four
  routes are registered.
- `PrincipalOrIpKeyResolverTest`: JWT-sub key, IP fallback, trusted
  `X-Forwarded-For` handling and the unknown-address bucket.

```bash
./mvnw test
```

## Build & run

```bash
./mvnw spring-boot:run          # needs Redis for rate-limited routes
docker build -t aislate/gateway .
```
