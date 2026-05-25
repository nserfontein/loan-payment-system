CREATE TABLE domain_events (
    event_id        VARCHAR(36)  NOT NULL PRIMARY KEY,
    aggregate_type  VARCHAR(64)  NOT NULL,
    aggregate_id    VARCHAR(36)  NOT NULL,
    sequence_number BIGINT       NOT NULL,
    event_type      VARCHAR(255) NOT NULL,
    payload         TEXT         NOT NULL,
    occurred_at     TIMESTAMP    NOT NULL,
    CONSTRAINT uk_domain_events_aggregate_sequence UNIQUE (aggregate_id, sequence_number)
);

CREATE INDEX ix_domain_events_aggregate ON domain_events(aggregate_id, sequence_number);
