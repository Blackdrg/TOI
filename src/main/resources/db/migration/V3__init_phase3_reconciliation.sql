-- Phase 3: Reconciliation, Layered Matching, Break Classification, Fail Prediction & Exception Queue

CREATE TABLE external_confirmations (
    confirmation_id        VARCHAR(64) PRIMARY KEY,
    external_ref           VARCHAR(64) NOT NULL,
    source_system          VARCHAR(64) NOT NULL,
    account_id             VARCHAR(64) NOT NULL,
    instrument_id          VARCHAR(64) NOT NULL,
    counterparty_id        VARCHAR(64) NOT NULL,
    side                   VARCHAR(8) NOT NULL,
    quantity               NUMERIC(24, 8) NOT NULL,
    price                  NUMERIC(24, 8) NOT NULL,
    currency               VARCHAR(3) NOT NULL,
    trade_date             DATE NOT NULL,
    settlement_date        DATE NOT NULL,
    settlement_instruction VARCHAR(128) NOT NULL,
    match_status           VARCHAR(16) NOT NULL,
    matched_trade_id       VARCHAR(64),
    event_time             TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE reconciliation_matches (
    match_id                  VARCHAR(64) PRIMARY KEY,
    match_layer               VARCHAR(24) NOT NULL,
    internal_trade_ids        VARCHAR(1024) NOT NULL,
    external_confirmation_ids VARCHAR(1024) NOT NULL,
    score                     DOUBLE PRECISION NOT NULL,
    event_time                TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time             TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE reconciliation_exceptions (
    exception_id             VARCHAR(64) PRIMARY KEY,
    break_type               VARCHAR(32) NOT NULL,
    internal_trade_id        VARCHAR(64),
    external_confirmation_id VARCHAR(64),
    owner                    VARCHAR(128) NOT NULL,
    sla_deadline             TIMESTAMP WITH TIME ZONE NOT NULL,
    escalation_level         INT NOT NULL,
    fail_probability         DOUBLE PRECISION NOT NULL,
    fail_reasons             VARCHAR(1024) NOT NULL,
    estimated_penalty        NUMERIC(24, 4) NOT NULL,
    financing_cost           NUMERIC(24, 4) NOT NULL,
    currency                 VARCHAR(3) NOT NULL,
    suggested_fix            VARCHAR(512) NOT NULL,
    status                   VARCHAR(24) NOT NULL,
    approved_by              VARCHAR(128),
    approval_note            VARCHAR(512),
    event_time               TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time            TIMESTAMP WITH TIME ZONE NOT NULL
);
