# content-service

Content lifecycle microservice for the Aislate platform. Users create
templates, publications and social posts, move them through a
DRAFT → PUBLISHED → ARCHIVED lifecycle, and every publish emits a
`content.published.v1` event through a transactional outbox. Deleting a user
(GDPR) erases all of their content via an idempotent Kafka consumer.

## Architecture: Vertical Slice

This service is the third architectural style in the monorepo, deliberately
contrasted with its siblings:

| Service          | Style                          | Organizing principle              |
|------------------|--------------------------------|-----------------------------------|
| identity-service | Clean Architecture             | Layers, dependencies point inward |
| billing-service  | CQRS                           | Write side vs read side           |
| content-service  | **Vertical Slice Architecture**| **One package per capability**    |

Instead of horizontal layers (controllers / services / repositories) that
every feature crosses, the code is cut **vertically by feature**. Each slice
owns everything it needs end to end: controller, use-case handlers, JPA
entity, Spring Data repository and DTOs.

```
com.aislate.content
├── templates/         ── slice: reusable content templates
│     TemplateController, CreateTemplate, ListMyTemplates, UpdateTemplate,
│     PublishTemplate, ArchiveTemplate, Template, TemplateRepository,
│     TemplateResponse, TemplateGdprEraser
├── publications/      ── slice: long-form publications
│     PublicationController, CreatePublication, GetPublication,
│     PublishPublication, ArchivePublication, Publication,
│     PublicationRepository, PublicationResponse, PublicationGdprEraser
├── socialposts/       ── slice: short posts + public keyset-paginated feed
│     SocialPostController, CreateSocialPost, GetFeed, PublishSocialPost,
│     SocialPost, SocialPostRepository, SocialPostResponse,
│     SocialPostGdprEraser
└── shared/            ── minimal shared kernel (the only cross-slice code)
      ContentStatus (State pattern), ContentType, exceptions
      web/        RFC 7807 Problem Details advice
      outbox/     Transactional Outbox (table, repository, scheduled relay)
      events/     content.published.v1 writer, event type constants
      idempotency/ processed_events ledger (Idempotent Consumer)
      messaging/  envelope parser, user.events listener, GDPR handler,
                  UserContentEraser extension point
```

**Rules of the style, as applied here:**

- A slice never imports from another slice — only from `shared`. The three
  entities are intentionally *not* unified behind a common `Content` base
  class: templates, publications and posts evolve independently, and a
  little duplication is cheaper than cross-slice coupling.
- Each use case is one file (`PublishTemplate`, `GetFeed`, ...) containing
  its command and handler. The unit of change is the feature: "add cover
  images to publications" touches exactly one package.
- `shared` stays small and generic (state machine, outbox, error contract).
  Anything only one slice needs lives in that slice.
- Cross-cutting behavior flows *into* slices through interfaces, never out
  of them: GDPR erasure is a `shared` handler discovering per-slice
  `UserContentEraser` beans, so `shared` never references a slice.

**Why here?** Content is a CRUD-plus-lifecycle domain with three
weakly-related capabilities. Layered architectures would force each tiny
feature through four horizontal packages and encourage a shared "God
service"; slices give high cohesion per feature, localized change and
trivially navigable code. The trade-off (accepted duplication between
slices, discipline required to keep the shared kernel small) is documented
by construction: the `ContentStatus` state machine is the one true shared
domain concept, so it is the one thing all slices reuse.

## The State pattern: content lifecycle

`shared/ContentStatus` implements the lifecycle as a State machine: each
enum constant is a concrete state deciding which transitions are legal from
it. Slices never write `if (status == ...)` — they call `status.publish()`,
`status.archive()` or `status.requireEditable()` and the current state
either returns the next state or throws `InvalidTransitionException`
(→ 409 Conflict).

```
            publish()               archive()
   DRAFT ──────────────▶ PUBLISHED ──────────────▶ ARCHIVED (terminal)
   editable              immutable                 read-only
```

| From \ action | `publish()`       | `archive()`      | edit body        |
|---------------|-------------------|------------------|------------------|
| DRAFT         | → PUBLISHED       | 409 (publish first) | allowed       |
| PUBLISHED     | 409 (already published) | → ARCHIVED | 409 (immutable once published) |
| ARCHIVED      | 409 (terminal)    | 409 (terminal)   | 409 (read-only)  |

Rules: a draft must be published before it can be archived; published
content is immutable (there is no "back to draft" transition — publishing is
a promise to readers, corrections are a new draft); archived is terminal.
Publishing atomically enqueues `content.published.v1` to the outbox in the
same transaction as the status flip.

## Endpoints

Identity: the API gateway validates the JWT and forwards the caller as the
`X-User-Id` header; this service trusts that header and never parses tokens.
Requests without it get 401. All errors are RFC 7807
`application/problem+json`.

| Method | Path                                     | Identity | Description |
|--------|------------------------------------------|----------|-------------|
| POST   | `/api/content/templates`                 | required | Create template (201, DRAFT) |
| GET    | `/api/content/templates?userId=me`       | required | List caller's templates, newest first |
| PUT    | `/api/content/templates/{id}`            | required | Edit name/body (DRAFT only, else 409) |
| POST   | `/api/content/templates/{id}/publish`    | required | DRAFT → PUBLISHED, emits event |
| POST   | `/api/content/templates/{id}/archive`    | required | PUBLISHED → ARCHIVED |
| POST   | `/api/content/publications`              | required | Create publication (201, DRAFT) |
| GET    | `/api/content/publications/{id}`         | required | Fetch own publication |
| POST   | `/api/content/publications/{id}/publish` | required | DRAFT → PUBLISHED, emits event |
| POST   | `/api/content/publications/{id}/archive` | required | PUBLISHED → ARCHIVED |
| POST   | `/api/content/social-posts`              | required | Create post (201, DRAFT, max 500 chars) |
| GET    | `/api/content/social-posts?limit=&before=` | public | Feed of PUBLISHED posts, keyset-paginated |
| POST   | `/api/content/social-posts/{id}/publish` | required | DRAFT → PUBLISHED, emits event |

**Ownership as 404.** Only the owner can read or mutate content. Content
that exists but belongs to somebody else answers exactly like content that
does not exist (404, never 403), so the API leaks nothing about which ids
exist — the monorepo-wide policy.

## Keyset pagination (the feed)

`GET /api/content/social-posts` pages with a cursor, not an offset:

```
GET /api/content/social-posts?limit=20
→ { "items": [...], "nextCursor": "2026-07-04T10:00:20Z_5f3a..." }
GET /api/content/social-posts?limit=20&before=2026-07-04T10:00:20Z_5f3a...
```

The cursor encodes `(created_at, id)` of the last item; the next page is
`WHERE (created_at, id) < cursor ORDER BY created_at DESC, id DESC`, backed
by the composite index `idx_social_posts_feed`.

**Why keyset and not OFFSET?**

1. **Stability under writes.** A feed is written constantly. With OFFSET,
   a post inserted while the client scrolls shifts every subsequent row, so
   page N+1 repeats or skips items. A keyset cursor is an absolute position:
   pages never overlap or leave gaps (this exact invariant is asserted in
   `SocialPostFeedPaginationTest`).
2. **Performance.** `OFFSET n` must scan and discard n rows — page 1000
   costs 1000× page 1. A keyset predicate is an index seek: every page is
   O(page size) regardless of depth.
3. **Tie safety.** `id` joins `created_at` in the key so posts created in
   the same instant still have a total order.

## Events

Contracts live in `contracts/events/`; everything travels in the shared
envelope (`envelope.schema.json`) with a UUID `eventId`.

**Produces** — `content.published.v1` → topic `content.events`
(payload: `userId`, `contentId`, `contentType` TEMPLATE|PUBLICATION|SOCIAL_POST,
`publishedAt`), via the **Transactional Outbox**: the publish use case writes
the outbox row in the same transaction as the status change; a `@Scheduled`
relay drains pending rows to Kafka (at-least-once, stable eventId for
downstream dedup). The relay is disabled in tests
(`content.outbox.enabled=false`).

**Consumes** — `user.deleted.v1` ← topic `user.events` (GDPR erasure step of
the user-deletion saga). The listener is a thin adapter; `GdprEventHandler`
is an **Idempotent Consumer**: the eventId is checked against and recorded
in `processed_events` in the same transaction as the deletes, so Kafka
redelivery is a no-op. Erasure fans out to all three slices through the
`UserContentEraser` interface.

## Patterns

| Pattern | Where | Why |
|---------|-------|-----|
| Vertical Slice Architecture | package layout | Cohesion by feature, localized change; deliberate contrast with Clean (identity) and CQRS (billing) |
| State | `shared/ContentStatus` | Lifecycle transitions encapsulated per state; illegal moves are unrepresentable outside 409s |
| Transactional Outbox | `shared/outbox` | Publish event iff the publish committed; no dual-write problem |
| Idempotent Consumer | `shared/idempotency` + `GdprEventHandler` | At-least-once Kafka delivery made safe |
| Keyset Pagination | `socialposts/GetFeed` | Stable, O(page) feed pages under concurrent writes |
| Optimistic Locking | `@Version` on all three entities | Concurrent mutations of the same content conflict instead of silently overwriting |

## Configuration

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/content_db` | PostgreSQL (schema via Flyway) |
| `DB_USERNAME` / `DB_PASSWORD` | `aislate` / `aislate` | DB credentials |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka |
| `TOPIC_CONTENT_EVENTS` | `content.events` | Produced topic |
| `TOPIC_USER_EVENTS` | `user.events` | Consumed topic |
| `OUTBOX_ENABLED` | `true` | Toggle the scheduled relay |
| `OUTBOX_POLL_INTERVAL_MS` | `1000` | Relay poll interval |

Port: **8084**.

## Build, test, run

```bash
./mvnw test                            # unit + slice tests (H2, no Docker/Kafka)
./mvnw spring-boot:run                 # needs PostgreSQL and Kafka from docker-compose
docker build -t aislate/content-service .
```

Tests never require Docker: persistence tests run on H2 in PostgreSQL mode
against the production Flyway migration, messaging handlers are tested with
in-memory fakes, and the web slice mocks only the repositories.
