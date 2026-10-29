


BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS g3.g3_device_data (
    dvc_pk_id   varchar(64)  NOT NULL,
    stream_nm   varchar(100) NOT NULL,
    measured_at timestamp    NOT NULL,
    payload     jsonb        NOT NULL,
    synced_at   timestamp    NOT NULL,
    PRIMARY KEY (dvc_pk_id, stream_nm, measured_at)
);

COMMENT ON TABLE  g3.g3_device_data IS 'G3 IoT 장비 측정값 원본. payload 는 스트림이 준 JSON 그대로';
COMMENT ON COLUMN g3.g3_device_data.measured_at IS 'IoT 가 준 타임스탬프(ms)를 Asia/Seoul 로 변환한 값';

CREATE INDEX IF NOT EXISTS ix_g3_device_data_measured_at ON g3.g3_device_data (measured_at DESC);

CREATE INDEX IF NOT EXISTS ix_g3_device_data_device_time ON g3.g3_device_data (dvc_pk_id, measured_at DESC);

COMMIT;
