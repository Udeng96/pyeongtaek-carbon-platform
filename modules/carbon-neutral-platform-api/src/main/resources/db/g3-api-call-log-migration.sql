

BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE public.api_collection_call_log
    DROP CONSTRAINT IF EXISTS api_collection_call_log_job_code_check;
ALTER TABLE public.api_collection_call_log
    ADD CONSTRAINT api_collection_call_log_job_code_check
    CHECK (job_code IN ('PET_STATUS','PET_COLLECTION_HO','KREMS_HO','BEMS_HO','G3_DEVICES','G3_RAW_HO'));
COMMENT ON TABLE public.api_collection_call_log IS
    'PET·G1·G3 수집 API 호출 이력. 성공은 유효 응답 수신이며 측정값 저장 성공과 별개.';
COMMIT;
