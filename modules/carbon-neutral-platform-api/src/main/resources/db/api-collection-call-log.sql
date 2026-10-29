CREATE TABLE IF NOT EXISTS public.api_collection_call_log (
    id uuid PRIMARY KEY,
    job_code varchar(40) NOT NULL CHECK (job_code IN ('PET_STATUS', 'PET_COLLECTION_HO', 'KREMS_HO', 'BEMS_HO', 'G3_DEVICES', 'G3_RAW_HO')),
    target_table varchar(100) NOT NULL,
    http_method varchar(10) NOT NULL DEFAULT 'GET',
    request_url text NOT NULL,
    request_params jsonb NOT NULL DEFAULT '{}'::jsonb,
    attempt_no integer NOT NULL DEFAULT 1,
    started_at timestamptz NOT NULL,
    finished_at timestamptz,
    duration_ms bigint,
    success_yn char(1) NOT NULL DEFAULT 'N' CHECK (success_yn IN ('Y', 'N')),
    call_status varchar(10) NOT NULL DEFAULT 'STARTED' CHECK (call_status IN ('STARTED', 'FINISHED')),
    http_status integer,
    received_count integer,
    error_type varchar(150),
    error_message varchar(500)
);
CREATE INDEX IF NOT EXISTS ix_api_collection_call_log_job_started
    ON public.api_collection_call_log(job_code, started_at DESC);
CREATE INDEX IF NOT EXISTS ix_api_collection_call_log_failed
    ON public.api_collection_call_log(started_at DESC) WHERE success_yn = 'N';
COMMENT ON TABLE public.api_collection_call_log IS
    'PET·G1·G3 주기 수집 API의 요청/페이지/재시도별 통신 이력. Y는 유효 응답 수신 성공(대상 테이블 저장 성공과 별개).';
COMMENT ON COLUMN public.api_collection_call_log.call_status IS
    'STARTED는 아직 결과가 확정되지 않은 요청. 프로세스 강제 종료 시 N/STARTED로 남음.';
COMMENT ON COLUMN public.api_collection_call_log.request_url IS
    '인증정보 및 쿼리 문자열을 제외한 외부 API URL';
