-- Phase 5: Compliance & Surveillance, Versioned Rules & Case Management

CREATE TABLE surveillance_rule_versions (
    rule_version_id VARCHAR(64) PRIMARY KEY,
    rule_type       VARCHAR(32) NOT NULL,
    version_number  INT NOT NULL,
    threshold_json  VARCHAR(1024) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      VARCHAR(128) NOT NULL,
    approved_by     VARCHAR(128),
    event_time      TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time   TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE surveillance_cases (
    case_id           VARCHAR(64) PRIMARY KEY,
    alert_type        VARCHAR(32) NOT NULL,
    rule_version_id   VARCHAR(64) NOT NULL,
    account_id        VARCHAR(64) NOT NULL,
    instrument_id     VARCHAR(64) NOT NULL,
    trader_id         VARCHAR(64),
    severity          VARCHAR(16) NOT NULL,
    evidence_json     VARCHAR(4000) NOT NULL,
    order_replay_json VARCHAR(4000) NOT NULL,
    status            VARCHAR(32) NOT NULL,
    true_positive     BOOLEAN,
    notes             VARCHAR(2000),
    decided_by        VARCHAR(128),
    event_time        TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time     TIMESTAMP WITH TIME ZONE NOT NULL
);
