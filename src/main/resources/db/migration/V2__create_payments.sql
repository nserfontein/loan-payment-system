CREATE TABLE payments (
    payment_id      VARCHAR(36)     NOT NULL PRIMARY KEY,
    loan_id         VARCHAR(36)     NOT NULL,
    tender_amount   DECIMAL(19, 4)  NOT NULL,
    tender_currency VARCHAR(3)      NOT NULL,
    created_at      TIMESTAMP       NOT NULL
);

CREATE INDEX ix_payments_loan_id ON payments(loan_id);
