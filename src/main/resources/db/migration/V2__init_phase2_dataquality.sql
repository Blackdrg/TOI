-- Phase 2: Data Cleaning, Identifier Mapping, Price Quality & Conflict Review Queue

CREATE TABLE raw_ingest_files (
    file_id       VARCHAR(64) PRIMARY KEY,
    source_name   VARCHAR(64) NOT NULL,
    format        VARCHAR(16) NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    sha256_hash   VARCHAR(64) NOT NULL,
    raw_content   BYTEA NOT NULL,
    record_count  INT NOT NULL,
    event_time    TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE instrument_identifiers (
    mapping_id     VARCHAR(64) PRIMARY KEY,
    instrument_id  VARCHAR(64) NOT NULL,
    id_type        VARCHAR(32) NOT NULL,
    id_value       VARCHAR(64) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to   DATE,
    event_time     TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_inst_id_lookup ON instrument_identifiers (id_type, id_value, effective_from, effective_to);

CREATE TABLE cleaned_prices (
    price_id         VARCHAR(64) PRIMARY KEY,
    instrument_id    VARCHAR(64) NOT NULL,
    source           VARCHAR(64) NOT NULL,
    unadjusted_price NUMERIC(24, 8) NOT NULL,
    adjusted_price   NUMERIC(24, 8) NOT NULL,
    currency         VARCHAR(3) NOT NULL,
    mad_z_score      DOUBLE PRECISION,
    quality_flag     VARCHAR(32) NOT NULL,
    event_time       TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_cleaned_prices_inst_time ON cleaned_prices (instrument_id, event_time);

CREATE TABLE data_conflicts (
    conflict_id     VARCHAR(64) PRIMARY KEY,
    entity_type     VARCHAR(64) NOT NULL,
    entity_id       VARCHAR(128) NOT NULL,
    field_name      VARCHAR(64) NOT NULL,
    candidates_json VARCHAR(4000) NOT NULL,
    chosen_source   VARCHAR(64),
    chosen_value    VARCHAR(512),
    status          VARCHAR(16) NOT NULL,
    reviewer        VARCHAR(128),
    resolution_note VARCHAR(512),
    event_time      TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_time   TIMESTAMP WITH TIME ZONE NOT NULL
);
