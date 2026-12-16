-- Phase 4: Risk Management, Limits & Repeatable Simulation Runs

CREATE TABLE risk_limits (
    limit_id            VARCHAR(64) PRIMARY KEY,
    account_id          VARCHAR(64) NOT NULL,
    max_gross_exposure  NUMERIC(24, 4) NOT NULL,
    max_single_name_pct DOUBLE PRECISION NOT NULL,
    max_var_99          NUMERIC(24, 4) NOT NULL,
    currency            VARCHAR(3) NOT NULL,
    event_time          TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time       TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE risk_simulation_runs (
    run_id             VARCHAR(64) PRIMARY KEY,
    account_id         VARCHAR(64) NOT NULL,
    method             VARCHAR(24) NOT NULL,
    confidence_level   DOUBLE PRECISION NOT NULL,
    horizon_days       INT NOT NULL,
    random_seed        BIGINT,
    num_paths          INT,
    inputs_hash        VARCHAR(64) NOT NULL,
    formula_version    VARCHAR(32) NOT NULL,
    var_amount         NUMERIC(24, 4) NOT NULL,
    expected_shortfall NUMERIC(24, 4) NOT NULL,
    currency           VARCHAR(3) NOT NULL,
    event_time         TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time      TIMESTAMP WITH TIME ZONE NOT NULL
);
