-- Stage A: Foundation Hardening (Concurrent Audit Lock, DB Users/MFA, Idempotency, Optimistic Locking, FX & Dividends)

CREATE TABLE audit_chain_head (
    head_id      INT PRIMARY KEY,
    last_entry_hash VARCHAR(64) NOT NULL
);

INSERT INTO audit_chain_head (head_id, last_entry_hash)
VALUES (1, '0000000000000000000000000000000000000000000000000000000000000000');

CREATE TABLE platform_users (
    username             VARCHAR(128) PRIMARY KEY,
    password_hash        VARCHAR(255) NOT NULL,
    roles                VARCHAR(256) NOT NULL,
    tenant_id            VARCHAR(64) NOT NULL,
    mfa_enabled          BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_secret_encrypted VARCHAR(512),
    enabled              BOOLEAN NOT NULL DEFAULT TRUE,
    version              BIGINT NOT NULL DEFAULT 0,
    event_time           TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time        TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE fx_rates (
    rate_id        VARCHAR(64) PRIMARY KEY,
    base_currency  VARCHAR(3) NOT NULL,
    quote_currency VARCHAR(3) NOT NULL,
    rate           NUMERIC(24, 8) NOT NULL,
    effective_date DATE NOT NULL,
    source         VARCHAR(64) NOT NULL,
    event_time     TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_fx_rates_lookup ON fx_rates (base_currency, quote_currency, effective_date);

CREATE TABLE dividend_entitlements (
    entitlement_id VARCHAR(64) PRIMARY KEY,
    action_id      VARCHAR(64) NOT NULL,
    account_id     VARCHAR(64) NOT NULL,
    instrument_id  VARCHAR(64) NOT NULL,
    ex_date        DATE NOT NULL,
    position_qty   NUMERIC(24, 8) NOT NULL,
    cash_amount    NUMERIC(24, 4) NOT NULL,
    currency       VARCHAR(3) NOT NULL,
    event_time     TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time  TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE trades ADD COLUMN idempotency_key VARCHAR(128);
ALTER TABLE trades ADD COLUMN amended_from_trade_id VARCHAR(64);
ALTER TABLE trades ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE trades ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
CREATE UNIQUE INDEX idx_trades_idempotency ON trades (idempotency_key);

ALTER TABLE approval_requests ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE data_conflicts ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE reconciliation_exceptions ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE surveillance_rule_versions ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE surveillance_cases ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE execution_orders ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
