ALTER TABLE risk_simulation_runs ADD COLUMN instrument_returns_json VARCHAR(8000);

DROP INDEX idx_execution_fills_exec_id;
ALTER TABLE execution_fills ADD COLUMN session_id VARCHAR(128);
ALTER TABLE execution_fills ADD COLUMN trade_date DATE;
CREATE UNIQUE INDEX idx_execution_fills_venue_session_date_exec
    ON execution_fills (venue, session_id, trade_date, exec_id);

ALTER TABLE approval_requests ADD COLUMN tenant_id VARCHAR(64) NOT NULL DEFAULT 'TENANT-1';
ALTER TABLE external_confirmations ADD COLUMN tenant_id VARCHAR(64) NOT NULL DEFAULT 'TENANT-1';
ALTER TABLE reconciliation_exceptions ADD COLUMN tenant_id VARCHAR(64) NOT NULL DEFAULT 'TENANT-1';

CREATE TABLE tenant_kill_switches (
    tenant_id VARCHAR(64) PRIMARY KEY,
    kill_switch_active BOOLEAN NOT NULL,
    updated_by VARCHAR(128) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
