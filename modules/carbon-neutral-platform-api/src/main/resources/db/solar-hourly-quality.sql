
CREATE TABLE IF NOT EXISTS g1.krems_hourly_expected_plant (
    plant_seq integer PRIMARY KEY,
    active_from date NOT NULL,
    observed_at timestamp NOT NULL DEFAULT localtimestamp
);
CREATE TABLE IF NOT EXISTS g1.krems_hourly_sync_status (
    sync_date date PRIMARY KEY,
    status varchar(24) NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    last_attempt_at timestamp NOT NULL,
    last_success_at timestamp,
    expected_cells integer NOT NULL DEFAULT 0,
    received_cells integer NOT NULL DEFAULT 0,
    missing_cells integer NOT NULL DEFAULT 0,
    invalid_cells integer NOT NULL DEFAULT 0,
    details jsonb NOT NULL DEFAULT '{}'::jsonb
);
CREATE INDEX IF NOT EXISTS ix_krems_hourly_sync_pending ON g1.krems_hourly_sync_status(status, sync_date);
