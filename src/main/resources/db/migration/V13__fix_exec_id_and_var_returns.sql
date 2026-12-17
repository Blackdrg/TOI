ALTER TABLE execution_fills ADD COLUMN exec_id VARCHAR(128);
CREATE UNIQUE INDEX idx_execution_fills_exec_id ON execution_fills (exec_id);

ALTER TABLE risk_simulation_runs ADD COLUMN daily_volatility DOUBLE PRECISION;
ALTER TABLE risk_simulation_runs ADD COLUMN returns_csv VARCHAR(4000);
