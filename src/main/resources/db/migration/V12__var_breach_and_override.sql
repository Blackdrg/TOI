ALTER TABLE risk_simulation_runs ADD COLUMN limit_breached BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE risk_simulation_runs ADD COLUMN breach_message VARCHAR(500);

CREATE TABLE risk_var_overrides (
    override_id VARCHAR(64) PRIMARY KEY,
    account_id VARCHAR(64) NOT NULL,
    requested_by VARCHAR(64) NOT NULL,
    approved_by VARCHAR(64) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    event_time TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_risk_var_overrides_acct ON risk_var_overrides (account_id, expires_at);
