-- Transactions: every scored payment event and its final decision.
CREATE TABLE transactions (
    id                      BIGSERIAL PRIMARY KEY,
    transaction_id          VARCHAR(64)  NOT NULL UNIQUE,
    merchant_id             VARCHAR(64)  NOT NULL,
    amount                  NUMERIC(18,2) NOT NULL,
    currency                VARCHAR(8)   NOT NULL,
    payment_method          VARCHAR(32)  NOT NULL,
    fraud_score             DOUBLE PRECISION,
    decision                VARCHAR(16)  NOT NULL,
    decision_layer          VARCHAR(16)  NOT NULL,
    blocked_reason          VARCHAR(255),
    processing_latency_ms   BIGINT,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_created_at ON transactions (created_at);
CREATE INDEX idx_transactions_merchant   ON transactions (merchant_id);
CREATE INDEX idx_transactions_decision   ON transactions (decision);

-- Fraud cases: REVIEW decisions queued for analyst triage.
CREATE TABLE fraud_cases (
    id              BIGSERIAL PRIMARY KEY,
    transaction_id  VARCHAR(64)  NOT NULL,
    merchant_id     VARCHAR(64)  NOT NULL,
    amount          NUMERIC(18,2) NOT NULL,
    fraud_score     DOUBLE PRECISION,
    status          VARCHAR(32)  NOT NULL DEFAULT 'PENDING_REVIEW',
    analyst_notes   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at     TIMESTAMPTZ
);

CREATE INDEX idx_fraud_cases_status     ON fraud_cases (status);
CREATE INDEX idx_fraud_cases_merchant   ON fraud_cases (merchant_id);
CREATE INDEX idx_fraud_cases_created_at ON fraud_cases (created_at);

-- Model versions: registry of trained models and their offline metrics.
CREATE TABLE model_versions (
    id              BIGSERIAL PRIMARY KEY,
    version         VARCHAR(32)  NOT NULL,
    training_date   TIMESTAMPTZ,
    auc_roc         DOUBLE PRECISION,
    precision_score DOUBLE PRECISION,
    recall_score    DOUBLE PRECISION,
    fpr             DOUBLE PRECISION,
    is_active       BOOLEAN NOT NULL DEFAULT FALSE,
    model_path      VARCHAR(255)
);
