-- Phase 6: Trade Execution, Order State Machine, Pre-Trade Controls & Fills

CREATE TABLE execution_orders (
    order_id         VARCHAR(64) PRIMARY KEY,
    client_order_id  VARCHAR(64) NOT NULL UNIQUE,
    account_id       VARCHAR(64) NOT NULL,
    instrument_id    VARCHAR(64) NOT NULL,
    side             VARCHAR(8) NOT NULL,
    quantity         NUMERIC(24, 8) NOT NULL,
    limit_price      NUMERIC(24, 8) NOT NULL,
    decision_price   NUMERIC(24, 8) NOT NULL,
    filled_quantity  NUMERIC(24, 8) NOT NULL,
    avg_fill_price   NUMERIC(24, 8),
    state            VARCHAR(24) NOT NULL,
    strategy         VARCHAR(24) NOT NULL,
    target_venue     VARCHAR(32) NOT NULL,
    reject_reason    VARCHAR(256),
    event_time       TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE execution_fills (
    fill_id                     VARCHAR(64) PRIMARY KEY,
    order_id                    VARCHAR(64) NOT NULL,
    venue                       VARCHAR(32) NOT NULL,
    quantity                    NUMERIC(24, 8) NOT NULL,
    price                       NUMERIC(24, 8) NOT NULL,
    implementation_shortfall_bps DOUBLE PRECISION NOT NULL,
    event_time                  TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time               TIMESTAMP WITH TIME ZONE NOT NULL
);
