-- identity-service initial schema
-- Owned by Flyway; Hibernate runs with ddl-auto=none against this schema.

CREATE TABLE users (
    id            UUID          NOT NULL,
    email         VARCHAR(320)  NOT NULL,
    password_hash VARCHAR(100)  NOT NULL,
    status        VARCHAR(32)   NOT NULL,
    roles         VARCHAR(255)  NOT NULL,
    registered_at TIMESTAMPTZ   NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL,
    updated_at    TIMESTAMPTZ   NOT NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE INDEX idx_users_status ON users (status);

CREATE TABLE refresh_tokens (
    id         UUID        NOT NULL,
    user_id    UUID        NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

-- Transactional outbox: primary key is the domain event id (idempotency).
CREATE TABLE outbox (
    id           UUID          NOT NULL,
    aggregate_id VARCHAR(64)   NOT NULL,
    event_type   VARCHAR(100)  NOT NULL,
    payload      TEXT          NOT NULL,
    occurred_at  TIMESTAMPTZ   NOT NULL,
    published_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT pk_outbox PRIMARY KEY (id)
);

-- Partial index keeps the pending-messages poll cheap as the table grows.
CREATE INDEX idx_outbox_pending ON outbox (occurred_at) WHERE published_at IS NULL;
