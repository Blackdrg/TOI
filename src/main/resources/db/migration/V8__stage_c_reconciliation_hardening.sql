-- Stage C: Reconciliation Hardening (Persisted Fail-Risk Model Versions)

CREATE TABLE fail_risk_model_versions (
    model_version_id      VARCHAR(64) PRIMARY KEY,
    version_number        INT NOT NULL,
    intercept             DOUBLE PRECISION NOT NULL,
    weights_json          VARCHAR(512) NOT NULL,
    training_sample_count INT NOT NULL,
    active                BOOLEAN NOT NULL,
    trained_by            VARCHAR(128) NOT NULL,
    event_time            TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time         TIMESTAMP WITH TIME ZONE NOT NULL
);
