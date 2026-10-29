package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

@Service
@Slf4j
@RequiredArgsConstructor
public class ApiCallAuditService {
    private final ApiCollectionCallLogRepository repository;

    /** Callers pass only endpoint/date/page/type parameters; never authentication headers or response bodies. */
    public record Call(String jobCode, String targetTable, String url, Map<String, Object> parameters, int attemptNo) {
        public Call {
            url = org.springframework.web.util.UriComponentsBuilder.fromUriString(url)
                    .userInfo(null).replaceQuery(null).fragment(null).build().toUriString();
            parameters = Map.copyOf(parameters);
        }
    }

    public <T> T fetch(Call call, Supplier<ResponseEntity<T>> request, ToIntFunction<T> validateAndCount) {
        UUID id = UUID.randomUUID();
        long start = System.nanoTime();
        // Commit before network access, including when the caller has an enclosing transaction.
        // If DB cannot record the attempt, do not make an untracked external request.
        repository.start(id, call, OffsetDateTime.now(ZoneOffset.UTC));
        Integer status = null;
        try {
            var response = request.get();
            status = response.getStatusCode().value();
            if (!response.getStatusCode().is2xxSuccessful())
                throw new IllegalStateException("Non-success response");
            T body = response.getBody();
            int count = validateAndCount.applyAsInt(body);
            repository.finish(id, OffsetDateTime.now(ZoneOffset.UTC), elapsed(start), true, status, count, null, null);
            return body;
        } catch (RuntimeException e) {
            if (e instanceof RestClientResponseException http) status = http.getStatusCode().value();
            String message = e instanceof ProviderResultException p ? "Provider resultCode=" + p.code()
                    : e instanceof RestClientResponseException ? "HTTP " + status
                    : e instanceof ResourceAccessException ? "Connection/read failure or timeout"
                    : "Request or response validation failed (" + e.getClass().getSimpleName() + ")";
            try {
                repository.finish(id, OffsetDateTime.now(ZoneOffset.UTC), elapsed(start), false, status, null,
                        e.getClass().getSimpleName(), message);
            } catch (RuntimeException logFailure) {
                // The precommitted N/STARTED row remains; never replace the original request exception.
                log.error("[ApiCallAudit] 결과 기록 실패 id={} job={} success=N http={} errorType={}",
                        id, call.jobCode(), status, e.getClass().getSimpleName());
                e.addSuppressed(logFailure);
            }
            throw e;
        }
    }

    private long elapsed(long start) { return (System.nanoTime() - start) / 1_000_000; }

    public static class ProviderResultException extends IllegalStateException {
        private final String code;
        public ProviderResultException(String code) {
            super("Provider returned unsuccessful resultCode");
            this.code = code != null && code.matches("[0-9]{1,6}") ? code : "INVALID";
        }
        public String code() { return code; }
    }
}
