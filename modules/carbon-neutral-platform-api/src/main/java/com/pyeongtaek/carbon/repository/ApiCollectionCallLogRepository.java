package com.pyeongtaek.carbon.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.service.ApiCallAuditService.Call;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ApiCollectionCallLogRepository {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void start(UUID id, Call call, OffsetDateTime startedAt) {
        String params;
        try { params = json.writeValueAsString(call.parameters()); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Invalid audit parameters", e); }
        jdbc.update("""
            INSERT INTO public.api_collection_call_log
              (id,job_code,target_table,request_url,request_params,attempt_no,started_at,success_yn,call_status)
            VALUES (:id,:job,:target,:url,CAST(:params AS jsonb),:attempt,:started,'N','STARTED')
            """, new MapSqlParameterSource().addValue("id", id).addValue("job", call.jobCode())
                .addValue("target", call.targetTable()).addValue("url", call.url())
                .addValue("params", params).addValue("attempt", call.attemptNo()).addValue("started", startedAt));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finish(UUID id, OffsetDateTime finishedAt, long durationMs, boolean success,
                       Integer httpStatus, Integer receivedCount, String errorType, String errorMessage) {
        jdbc.update("""
            UPDATE public.api_collection_call_log SET finished_at=:finished,duration_ms=:duration,
              success_yn=:success,call_status='FINISHED',http_status=:http,received_count=:count,
              error_type=:errorType,error_message=:error WHERE id=:id
            """, new MapSqlParameterSource().addValue("id", id).addValue("finished", finishedAt)
                .addValue("duration", durationMs).addValue("success", success ? "Y" : "N")
                .addValue("http", httpStatus).addValue("count", receivedCount)
                .addValue("errorType", errorType).addValue("error", errorMessage));
    }
}
