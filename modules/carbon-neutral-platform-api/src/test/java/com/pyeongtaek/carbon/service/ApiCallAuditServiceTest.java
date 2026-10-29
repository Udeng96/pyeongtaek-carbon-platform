package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApiCallAuditServiceTest {
    final ApiCollectionCallLogRepository repo = mock(ApiCollectionCallLogRepository.class);
    final ApiCallAuditService service = new ApiCallAuditService(repo);
    final ApiCallAuditService.Call call = new ApiCallAuditService.Call("PET_STATUS", "g4.petlang_machine_status",
            "http://127.0.0.1:18090/api/status", Map.of("size", 200), 1);

    @Test void recordsStartBeforeRequestAndSuccessEvenForZeroRows() {
        var result = service.fetch(call, () -> {
            verify(repo).start(any(), eq(call), any());
            return ResponseEntity.ok("empty");
        }, body -> 0);
        assertEquals("empty", result);
        verify(repo).finish(any(), any(), anyLong(), eq(true), eq(200), eq(0), isNull(), isNull());
    }

    @Test void timeoutRecordsFailureWithoutLeakingExceptionDetails() {
        var error = new ResourceAccessException("secret header value must not be stored");
        assertSame(error, assertThrows(ResourceAccessException.class,
                () -> service.fetch(call, () -> { throw error; }, body -> 0)));
        verify(repo).finish(any(), any(), anyLong(), eq(false), isNull(), isNull(),
                eq("ResourceAccessException"), eq("Connection/read failure or timeout"));
    }

    @Test void invalidBodyRecordsFailureEvenWhenHttpIs200() {
        assertThrows(IllegalStateException.class, () -> service.fetch(call, () -> ResponseEntity.ok("bad"),
                body -> { throw new IllegalStateException("Invalid response containing secrets"); }));
        verify(repo).finish(any(), any(), anyLong(), eq(false), eq(200), isNull(), eq("IllegalStateException"),
                eq("Request or response validation failed (IllegalStateException)"));
    }

    @Test void unavailableAuditDbPreventsUntrackedRequest() {
        doThrow(new IllegalStateException("DB unavailable")).when(repo).start(any(), any(), any());
        var requested = new AtomicBoolean();
        assertThrows(IllegalStateException.class, () -> service.fetch(call, () -> {
            requested.set(true); return ResponseEntity.ok("data");
        }, body -> 1));
        assertFalse(requested.get());
    }

    @Test void failedFinishKeepsOriginalRequestErrorAndPrecommittedRecord() {
        doThrow(new IllegalStateException("DB unavailable")).when(repo)
                .finish(any(), any(), anyLong(), anyBoolean(), any(), any(), any(), any());
        var error = new ResourceAccessException("Timeout");
        assertSame(error, assertThrows(ResourceAccessException.class,
                () -> service.fetch(call, () -> { throw error; }, body -> 0)));
        verify(repo).start(any(), eq(call), any());
        assertEquals(1, error.getSuppressed().length);
    }

    @Test void urlDoesNotRetainUserInfoOrQueryCredentials() {
        var safe = new ApiCallAuditService.Call("PET_STATUS", "g4.petlang_machine_status",
                "http://sample-user:sample-password@127.0.0.1:18090/status?api_key=secret#fragment", Map.of(), 1);
        assertEquals("http://127.0.0.1:18090/status", safe.url());
    }
}
