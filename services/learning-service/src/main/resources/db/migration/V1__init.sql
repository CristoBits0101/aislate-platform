-- learning-service initial schema
-- Owned by Flyway; Hibernate runs with ddl-auto=none against this schema.

CREATE TABLE decks (
    id         UUID         NOT NULL,
    user_id    UUID         NOT NULL,
    name       VARCHAR(100) NOT NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_decks PRIMARY KEY (id)
);

CREATE INDEX idx_decks_user_id ON decks (user_id);

CREATE TABLE cards (
    id              UUID             NOT NULL,
    deck_id         UUID             NOT NULL,
    user_id         UUID             NOT NULL,
    front           VARCHAR(2000)    NOT NULL,
    back            VARCHAR(2000)    NOT NULL,
    easiness_factor DOUBLE PRECISION NOT NULL,
    repetitions     INTEGER          NOT NULL,
    interval_days   INTEGER          NOT NULL,
    due_at          TIMESTAMPTZ      NOT NULL,
    created_at      TIMESTAMPTZ      NOT NULL,
    updated_at      TIMESTAMPTZ      NOT NULL,
    CONSTRAINT pk_cards PRIMARY KEY (id),
    CONSTRAINT fk_cards_deck FOREIGN KEY (deck_id) REFERENCES decks (id) ON DELETE CASCADE
);

CREATE INDEX idx_cards_deck_id ON cards (deck_id);

-- The persistent priority queue of spaced repetition: due-card queries are
-- an index range scan over (user_id, due_at), already sorted by urgency.
CREATE INDEX idx_cards_user_due ON cards (user_id, due_at);

-- Consumer-side idempotency ledger: PK is the consumed event id, so a Kafka
-- redelivery of the same event can never be processed twice.
CREATE TABLE processed_events (
    event_id     UUID         NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_processed_events PRIMARY KEY (event_id)
);

-- Transactional outbox: primary key is the domain event id (idempotency).
CREATE TABLE outbox (
    id           UUID         NOT NULL,
    aggregate_id VARCHAR(64)  NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      TEXT         NOT NULL,
    occurred_at  TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_outbox PRIMARY KEY (id)
);

-- Partial index keeps the pending-messages poll cheap as the table grows.
CREATE INDEX idx_outbox_pending ON outbox (occurred_at) WHERE published_at IS NULL;
