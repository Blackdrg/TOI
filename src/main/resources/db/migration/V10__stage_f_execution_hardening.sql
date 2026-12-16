-- Stage F: Execution Hardening (Persisted Kill Switch & Safe Mode, Order Cancel/Replace)

CREATE TABLE execution_safety_state (
    state_id            INT PRIMARY KEY,
    kill_switch_active  BOOLEAN NOT NULL,
    market_data_healthy BOOLEAN NOT NULL,
    risk_checks_healthy BOOLEAN NOT NULL,
    updated_by          VARCHAR(128) NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

INSERT INTO execution_safety_state (
    state_id, kill_switch_active, market_data_healthy, risk_checks_healthy, updated_by, updated_at
) VALUES (1, FALSE, TRUE, TRUE, 'system', CURRENT_TIMESTAMP);
