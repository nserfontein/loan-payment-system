CREATE TABLE loans (
    loan_id          VARCHAR(36)     NOT NULL PRIMARY KEY,
    loan_amount      DECIMAL(19, 4)  NOT NULL,
    loan_currency    VARCHAR(3)      NOT NULL,
    term_months      INTEGER         NOT NULL,
    current_balance  DECIMAL(19, 4)  NOT NULL,
    balance_currency VARCHAR(3)      NOT NULL,
    status           VARCHAR(16)     NOT NULL,
    created_at       TIMESTAMP       NOT NULL,
    version          BIGINT          NOT NULL
);
