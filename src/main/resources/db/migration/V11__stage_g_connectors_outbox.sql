-- Stage G: Connectors (Transactional Outbox, Retries & Dead-Letter Queue)

CREATE TABLE outbox_events (
    event_id        VARCHAR(64) PRIMARY KEY,
    topic           VARCHAR(128) NOT NULL,
    partition_key   VARCHAR(128) NOT NULL,
    payload         VARCHAR(4000) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    retry_count     INT NOT NULL DEFAULT 0,
    last_error      VARCHAR(512),
    next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_outbox_pending ON outbox_events (status, next_attempt_at);
