# identity-service

Authentication and user lifecycle microservice for the Aislate platform. It
registers users, issues RS256-signed access tokens with rotating opaque
refresh tokens, exposes its public key as JWKS, and publishes domain events
to Kafka through a transactional outbox.

## Architecture

Strict Clean Architecture. Dependencies point inwards only: the domain has
zero framework imports, the application layer depends on the domain, and all
frameworks (Spring MVC, JPA, Kafka, jjwt) live in adapters at the edge.

```
            +--------------------------------------------------------------+
            |                        adapter (in)                          |
            |   web: REST controllers, DTOs, RFC 7807 error handling       |
            |   security: JWT bearer authentication filter                 |
            +------------------------------+-------------------------------+
                                           | calls
                                           v
            +--------------------------------------------------------------+
            |                        application                           |
            |   port/in:  RegisterUser, AuthenticateUser, RefreshToken,    |
            |             GetUser, DeleteUser (commands/results = records) |
            |   service:  @Transactional use case implementations          |
            |   port/out: UserRepository, PasswordHasher, TokenIssuer,     |
            |             RefreshTokenStore, Outbox, Clock                 |
            +------------------------------+-------------------------------+
                                           | uses
                                           v
            +--------------------------------------------------------------+
            |                          domain                              |
            |   User (aggregate root) . UserId / EmailAddress /            |
            |   HashedPassword (value objects) . UserStatus .              |
            |   UserRegistered / UserDeleted (domain events) .             |
            |   PasswordPolicy (composable strategy) . domain exceptions   |
            |                 (pure Java, no Spring/JPA)                   |
            +--------------------------------------------------------------+
                                           ^
                                           | implements ports
            +------------------------------+-------------------------------+
            |                        adapter (out)                         |
            |   persistence: JPA entities + Spring Data + mapping,         |
            |                optimistic locking (@Version)                 |
            |   security:    BCrypt hasher, RS256 key provider,            |
            |                jjwt token issuer                             |
            |   outbox:      outbox table + scheduled Kafka relay          |
            +--------------------------------------------------------------+
```

## Endpoints

| Method | Path                     | Auth   | Description                                    |
|--------|--------------------------|--------|------------------------------------------------|
| POST   | `/api/auth/register`     | Public | Register a new account (201, `RegisterResponse`) |
| POST   | `/api/auth/login`        | Public | Email/password login, returns token pair       |
| POST   | `/api/auth/refresh`      | Public | Rotate a refresh token, returns new pair       |
| GET    | `/api/users/me`          | Bearer | Profile of the authenticated user              |
| DELETE | `/api/users/me`          | Bearer | Request account deletion (204)                 |
| GET    | `/.well-known/jwks.json` | Public | RS256 public key as a JWK Set                  |
| GET    | `/swagger-ui.html`       | Public | OpenAPI documentation (springdoc)              |

Errors follow RFC 7807 Problem Details (`application/problem+json`).

## Security model

- **Access tokens**: RS256 JWTs (jjwt), 15 minutes TTL, claims `sub` (user
  id), `email`, `roles`, header `kid`. Other services validate them offline
  against `/.well-known/jwks.json`.
- **Keys**: loaded from `JWT_PRIVATE_KEY_PEM` / `JWT_PUBLIC_KEY_PEM`
  (PKCS#8 / X.509 PEM); when absent an ephemeral dev key pair is generated
  at startup.
- **Refresh tokens**: 256-bit opaque values, single-use with rotation.
  Only the SHA-256 fingerprint is persisted; expired/rotated/revoked tokens
  are rejected. All tokens are revoked on account deletion.
- **Passwords**: BCrypt, validated against a composable password policy
  before hashing.

## Events

Domain events are written to the `outbox` table in the same transaction as
the state change (Transactional Outbox). A scheduled relay publishes pending
rows to the Kafka topic `user.events` (keyed by aggregate id) and stamps
`published_at`, giving at-least-once delivery; consumers deduplicate with
`eventId`. Envelope and payloads follow `contracts/events/`:

- `user.registered.v1` — `{userId, email, registeredAt}`
- `user.deleted.v1` — `{userId, requestedAt, reason}`

## Patterns

- **Clean Architecture** (ports and adapters, dependency rule enforced)
- **Aggregate Root** — `User` owns all state transitions and invariants
- **Value Object** — `UserId`, `EmailAddress`, `HashedPassword`
- **Domain Event** — `UserRegistered`, `UserDeleted` behind `DomainEvent`
- **Factory** — `User.register(...)` validates invariants and records events
- **Repository** — `UserRepositoryPort` + `UserPersistenceAdapter`
- **Transactional Outbox + Polling Relay** — `OutboxJpaAdapter` + `OutboxRelay`
- **Strategy** — `PasswordPolicy` with composable rules (`CompositePasswordPolicy`)
- **Idempotency** — unique `email` constraint; outbox primary key = `eventId`
- **Optimistic Locking** — `@Version` on `users`

## Running locally

Prerequisites: JDK 17, PostgreSQL on `localhost:5432` (database
`identity_db`, user/password `aislate`/`aislate`) and Kafka on
`localhost:9092`. All values are overridable via environment variables
(`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`,
`KAFKA_BOOTSTRAP_SERVERS`, `SERVER_PORT`).

```bash
# run the service (port 8081), Flyway migrates the schema on startup
./mvnw spring-boot:run

# run the tests (H2 in-memory, no Docker, no Kafka required)
./mvnw test

# build the container image
docker build -t aislate/identity-service .
```

Quick smoke test:

```bash
curl -s -X POST localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"Str0ngPass"}'

curl -s -X POST localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"Str0ngPass"}'
```

## Testing strategy

- **Domain**: pure unit tests of aggregate invariants, value object
  validation and the password policy.
- **Application**: use case tests with hand-written in-memory fakes
  (no mocking framework) asserting orchestration, e.g. registration
  persists the user *and* appends `user.registered.v1` to the outbox.
- **Persistence**: `@DataJpaTest` slice against H2 verifying the
  JPA/domain mapping round trip and optimistic lock version increments.

The outbox relay and Flyway are disabled under test; tests never require
Docker or external services.
