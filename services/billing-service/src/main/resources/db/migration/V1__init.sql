-- Billing service schema.
-- Kept ANSI-compatible so the same migration runs on PostgreSQL (dev/prod)
-- and H2 in PostgreSQL mode (tests).

-- Write model: one quota account per user, optimistic locking via version.
CREATE TABLE quota_accounts (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL,
    plan                VARCHAR(16) NOT NULL,
    monthly_token_limit BIGINT NOT NULL,
    consumed_tokens     BIGINT NOT NULL DEFAULT 0,
    window_start        DATE NOT NULL,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_quota_accounts_user UNIQUE (user_id)
);

-- Read model: per-user, per-day usage projection for the usage endpoint.
CREATE TABLE usage_daily (
    user_id       UUID NOT NULL,
    day           DATE NOT NULL,
    input_tokens  BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    requests      BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_usage_daily PRIMARY KEY (user_id, day)
);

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
