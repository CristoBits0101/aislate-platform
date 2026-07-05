-- Content service schema.
-- Kept ANSI-compatible so the same migration runs on PostgreSQL (dev/prod)
-- and H2 in PostgreSQL mode (tests).

-- Templates slice: reusable content templates.
CREATE TABLE templates (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL,
    name       VARCHAR(200) NOT NULL,
    body       TEXT NOT NULL,
    status     VARCHAR(16) NOT NULL,
    version    BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_templates_user_status ON templates (user_id, status);

-- Publications slice: long-form publications.
CREATE TABLE publications (
    id           UUID PRIMARY KEY,
    user_id      UUID NOT NULL,
    title        VARCHAR(300) NOT NULL,
    body         TEXT NOT NULL,
    status       VARCHAR(16) NOT NULL,
    version      BIGINT NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_publications_user_status ON publications (user_id, status);

-- Socialposts slice: short posts surfaced in the public feed.
CREATE TABLE social_posts (
    id           UUID PRIMARY KEY,
    user_id      UUID NOT NULL,
    body         VARCHAR(500) NOT NULL,
    status       VARCHAR(16) NOT NULL,
    version      BIGINT NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_social_posts_user_status ON social_posts (user_id, status);
-- Keyset pagination: the feed seeks on (created_at, id), so this composite
-- index turns every page into an index range scan regardless of depth.
CREATE INDEX idx_social_posts_feed ON social_posts (created_at, id);

-- Idempotent consumer ledger: one row per processed Kafka eventId.
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Transactional outbox: domain events awaiting publication to Kafka.
CREATE TABLE outbox (
    id           UUID PRIMARY KEY,
    event_type   VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_outbox_pending ON outbox (published_at, created_at);
