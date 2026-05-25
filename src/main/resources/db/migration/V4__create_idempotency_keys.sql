CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(64) NOT NULL PRIMARY KEY,
    payment_id      VARCHAR(36) NOT NULL,
    request_hash    VARCHAR(64) NOT NULL,
    response_body   TEXT        NOT NULL,
    created_at      TIMESTAMP   NOT NULL
);
