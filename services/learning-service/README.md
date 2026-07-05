# learning-service

Spaced-repetition microservice of the Aislate platform: users build decks of
flashcards and the service schedules reviews with a faithful, pure-domain
implementation of the **SuperMemo-2 (SM-2)** algorithm.

- **Port:** 8083 (`SERVER_PORT`)
- **Database:** PostgreSQL `learning_db` (Flyway-managed schema)
- **Messaging:** Kafka — produces `learning.card-reviewed.v1`, consumes `user.deleted.v1`

## Architecture

Clean Architecture with the dependency rule pointing inward. The domain has
zero framework dependencies — no Spring, no JPA, no Jackson.

```
            +-----------------------------------------------------------+
            |                        adapter/                           |
            |                                                           |
            |  in/web        REST controllers, DTOs, RFC 7807 handler   |
            |  in/messaging  @KafkaListener for user.events             |
            |  out/persistence  JPA entities + mapping adapter          |
            |  out/outbox    outbox table + @Scheduled relay to Kafka   |
            +------------------------------+----------------------------+
                                           |
            +------------------------------v----------------------------+
            |                      application/                         |
            |                                                           |
            |  port/in    CreateDeck, AddCard, GetDueCards,             |
            |             ReviewCard, DeleteUserData (use cases)        |
            |  port/out   DeckRepository, Outbox, ProcessedEvents,      |
            |             Clock (driven ports)                          |
            |  service    @Transactional orchestration                  |
            +------------------------------+----------------------------+
                                           |
            +------------------------------v----------------------------+
            |                         domain/                           |
            |                     (pure Java, no Spring/JPA)            |
            |                                                           |
            |  model       Deck (aggregate), Card, ReviewState (VO)     |
            |  scheduling  Sm2Algorithm  <- the scheduler               |
            |  event       DomainEvent, CardReviewed                    |
            |  exception   DeckFull, DuplicateCard, InvalidQuality, ... |
            +-----------------------------------------------------------+
```

## The SM-2 algorithm

`domain/scheduling/Sm2Algorithm` is a pure function over an immutable value
object:

```java
ReviewState next(ReviewState current, int quality, Instant reviewedAt)
```

`ReviewState` carries the three SM-2 variables plus the derived due date:
`(easinessFactor, repetitions, intervalDays, dueAt)`.

Each review is graded 0-5. The transition is:

**Failure (`quality < 3`)** — the card was forgotten:

```
repetitions' = 0
interval'    = 1 day
EF'          = EF          (unchanged, per the original 1987 spec)
```

**Success (`quality >= 3`)** — first update the easiness factor:

```
EF' = EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
EF' = max(EF', 1.3)                    // hard floor
```

so `q = 5` adds `+0.10`, `q = 4` adds `0`, `q = 3` adds `-0.14`. The floor of
1.3 keeps the interval progression from degenerating (an EF near 1.0 would
freeze intervals forever). Then the interval grows:

```
I(1) = 1 day
I(2) = 6 days
I(n) = round(I(n-1) * EF')             for n > 2
```

and `dueAt = reviewedAt + interval`. A well-known card therefore follows the
classic `1 -> 6 -> 15 -> 38 -> ...` day progression (with EF 2.5), while hard
cards get reviewed more often and easy cards drift far into the future.

Because the algorithm is deterministic and side-effect free, it is specified
by an exhaustive table-driven test (`Sm2AlgorithmTest`): each row is one
transition of the state machine.

### The persistent priority queue

"What should I study next?" is a priority-queue problem: pop the card with
the smallest `dueAt`. Instead of keeping a heap in memory, the composite
B-tree index on `cards (user_id, due_at)` *is* the priority queue,
persistent and shared across instances: the due-cards query is an index
range scan (`due_at <= now`) that returns rows already ordered by urgency —
no sort node, O(log n) to the first result.

## REST API

The API gateway authenticates the JWT and forwards the subject as the
`X-User-Id` header; this service trusts it and runs no security layer of its
own (it is only reachable on the internal network).

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/learning/decks` | Create a deck. Body: `{"name": "..."}` -> 201 |
| POST | `/api/learning/decks/{deckId}/cards` | Add a card. Body: `{"front": "...", "back": "..."}` -> 201 |
| GET | `/api/learning/decks/{deckId}/due` | Cards with `dueAt <= now`, ordered by `dueAt` ascending -> 200 |
| POST | `/api/learning/decks/{deckId}/cards/{cardId}/review` | Grade a review. Body: `{"quality": 0..5}` -> 200 with the new schedule |

Errors follow **RFC 7807 Problem Details**: validation failures and invalid
quality are `400`, unknown/foreign decks and cards are `404` (ownership is
never leaked), a full deck (max 1000 cards) or duplicate front text is `409`.

## Events

Contracts live in `contracts/events/`.

**Produces** — `learning.card-reviewed.v1` on topic `learning.events`, wrapped
in the platform envelope:

```json
{
  "userId": "...", "deckId": "...", "cardId": "...",
  "quality": 4, "nextDueAt": "...", "reviewedAt": "..."
}
```

Published through a **transactional outbox**: the review and the event row
commit in one transaction; a `@Scheduled` relay ships pending rows to Kafka
(keyed by deck id for per-aggregate ordering) and stamps `published_at`.
Delivery is at-least-once; consumers deduplicate on `eventId`.

**Consumes** — `user.deleted.v1` from topic `user.events` (the GDPR erasure
step of the choreographed saga). The listener is a thin adapter; the handler
purges all decks/cards of the user and is **idempotent**: every consumed
`eventId` is recorded in `processed_events` inside the same transaction, so
redeliveries are skipped.

## Patterns

- **Clean / Hexagonal Architecture** — pure domain, use-case ports, adapters.
- **Transactional Outbox + polling relay** — atomic state change + event.
- **Idempotent consumer** — `processed_events` ledger keyed by event id.
- **Choreographed saga** — GDPR erasure driven by `user.deleted.v1`.
- **Optimistic locking** — `@Version` on the deck aggregate.
- **Persistence-agnostic domain** — JPA entities are separate classes mapped
  by the adapter; Flyway owns the schema (`ddl-auto=none`).

## Running

```bash
# Dev (needs PostgreSQL on :5432 and Kafka on :9092)
./mvnw spring-boot:run

# Tests (H2 in-memory, no Docker, no Kafka)
./mvnw test

# Container
docker build -t aislate/learning-service .
```
