package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.petlang.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PetlangHourlySyncTest {
    final RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:18090");
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final PetlangCollectionHourlyRepository repo = mock(PetlangCollectionHourlyRepository.class);
    final PetlangCollectionDailyRepository daily = mock(PetlangCollectionDailyRepository.class);
    final com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository auditRepo =
            mock(com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository.class);
    final PetlangCollectionSyncService service = new PetlangCollectionSyncService(
            daily, mock(PetlangCollectionMonthlyRepository.class), builder,
            new ApiCallAuditService(auditRepo), repo);

    PetlangHourlySyncTest() {
        ReflectionTestUtils.setField(service, "restClient", builder.build());
        // 대기는 제공처 보호용이라 테스트에서는 0 으로 둔다
        ReflectionTestUtils.setField(service, "requestIntervalMs", 0L);
        ReflectionTestUtils.setField(service, "retryWaitMs", 0L);
        ReflectionTestUtils.setField(service, "initialFromValue", "2025-09-01");
    }

    @Test void cumulativeStartConfigIsOptionalAndExplicitValueWins() throws Exception {
        var environment = new org.springframework.mock.env.MockEnvironment();
        for (Class<?> type : java.util.List.of(PetlangCollectionSyncService.class, PetCarbonReductionService.class)) {
            String value = type.getDeclaredField("cumulativeFrom")
                    .getAnnotation(org.springframework.beans.factory.annotation.Value.class).value();
            assertEquals("2025-09-01", environment.resolveRequiredPlaceholders(value));
        }
        environment.setProperty("petlang.cumulative-from", "2026-01-01");
        String value = PetlangCollectionSyncService.class.getDeclaredField("cumulativeFrom")
                .getAnnotation(org.springframework.beans.factory.annotation.Value.class).value();
        assertEquals("2026-01-01", environment.resolveRequiredPlaceholders(value));
    }

    @Test void facilitySeparatesTodayFromWholePeriodCumulative() {
        var today = HomeYear.today();
        when(repo.totalsForMachine("M1", today, today)).thenReturn(
                java.util.Map.of("quantity", 47L, "weight_g", 1359L, "records", 1L));
        when(repo.totalsForMachine("M1", java.time.LocalDate.of(2025, 9, 1), today)).thenReturn(
                java.util.Map.of("quantity", 24153L, "weight_g", 5000L, "records", 200L));
        var result = service.getLiveStats("M1");
        assertEquals(java.util.Set.of("machineCode", "todayQuantity", "todayWeight", "cumulativeQuantity"), result.keySet());
        assertEquals(47L, result.get("todayQuantity"));
        assertEquals(1359L, result.get("todayWeight"));
        assertEquals(24153L, result.get("cumulativeQuantity"));
        verify(repo).totalsForMachine("M1", today, today);
        verify(repo).totalsForMachine("M1", java.time.LocalDate.of(2025, 9, 1), today);
        verifyNoMoreInteractions(repo);
        server.verify(); // No provider request was expected.
    }

    @Test void missingTodayDoesNotMislabelPreviousDayAsToday() {
        when(repo.totalsForMachine(eq("M1"), any(), any())).thenReturn(
                java.util.Map.of("quantity", 0L, "weight_g", 0L, "records", 0L));
        var result = service.getLiveStats("M1");
        assertNull(result.get("todayQuantity"));
        assertNull(result.get("todayWeight"));
        assertEquals(0L, result.get("cumulativeQuantity"));
        server.verify();
    }

    @Test void rateLimitStopsImmediateHourlyRetriesButKeepsFailureAudit() {
        server.expect(anything()).andRespond(withStatus(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS));
        service.scheduledHourlySync();
        verifyNoInteractions(repo);
        verify(auditRepo).start(any(), any(), any());
        verify(auditRepo).finish(any(), any(), anyLong(), eq(false), eq(429), isNull(), anyString(), eq("HTTP 429"));
        assertFalse(((AtomicBoolean) ReflectionTestUtils.getField(service, "hourlyRunning")).get());
        server.verify();
    }

    /**
     * 429 를 만나면 같은 날짜를 maxRetries 번까지 다시 받고(2026-10-06 제공처 요청),
     * 그래도 막히면 다음 날짜로 넘어가지 않고 멈춘다. 막히는 중에 계속 치지 않기 위해서다.
     */
    @Test void rateLimitRetriesSameDateThenStopsBeforeRequestingAnotherDate() {
        int maxRetries = (int) ReflectionTestUtils.getField(service, "maxRetries");
        var yesterday = HomeYear.today().minusDays(1);
        var firstMissing = yesterday.minusDays(1);
        when(daily.findDistinctCollectionDatesSince(any())).thenReturn(
                java.time.LocalDate.of(2025, 9, 1).datesUntil(firstMissing).toList());
        // 같은 날짜만 maxRetries 번 — 그 뒤 다른 날짜 요청이 없어야 한다
        for (int i = 0; i < maxRetries; i++) {
            server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/collection-summary?from="+firstMissing+"&to="+firstMissing))
                    .andRespond(withStatus(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS));
        }
        service.backfillMissingDaily();
        verify(daily).findDistinctCollectionDatesSince(any());
        verifyNoMoreInteractions(daily);
        assertFalse(((AtomicBoolean) ReflectionTestUtils.getField(service, "recoveryRunning")).get());
        server.verify();
    }


    /**
     * 구간 재적재는 실패해도 멈추지 않고 끝까지 간다 (2026-10-06 사용자 결정).
     * 못 받은 날짜는 failedDays 로 모아 돌려주고, 구간이 걸친 달의 월별도 함께 갱신한다.
     */
    @Test void rangeSyncKeepsGoingAfterFailureAndReportsFailedDates() {
        var from = java.time.LocalDate.of(2025, 4, 3);
        var to = java.time.LocalDate.of(2025, 4, 5);
        String body = """
                {"data":{"content":[{"machineCode":"M1","totalQuantity":12,"totalWeight":250}]}}""";

        // 4/3 성공, 4/4 는 서버 오류, 4/5 성공
        server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/collection-summary?from=2025-04-03&to=2025-04-03"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/collection-summary?from=2025-04-04&to=2025-04-04"))
                .andRespond(withServerError());
        server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/collection-summary?from=2025-04-05&to=2025-04-05"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        // 구간이 걸친 달(2025-04) 월별도 이어서 받는다
        server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/collection-summary?from=2025-04-01&to=2025-04-30"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        var logFile = java.nio.file.Path.of(System.getProperty("java.io.tmpdir"),
                "petlang-failed-" + System.nanoTime() + ".txt");
        ReflectionTestUtils.setField(service, "failedLogPath", logFile.toString());

        var result = service.syncRange(from, to);

        assertEquals(2, result.get("savedDays"));
        assertEquals(List.of("2025-04-04"), result.get("failedDays"));
        assertEquals(1, result.get("savedMonths"));
        assertEquals(List.of(), result.get("failedMonths"));
        server.verify();

        // 실패한 날짜가 그대로 다시 돌릴 수 있게 한 줄에 하나씩 파일로 남는다
        try {
            var lines = java.nio.file.Files.readAllLines(logFile);
            assertTrue(lines.get(0).startsWith("#"), "첫 줄은 언제·어느 구간인지 설명");
            assertEquals(List.of("2025-04-04"), lines.subList(1, lines.size()));
            assertEquals(logFile.toAbsolutePath().toString(), result.get("failedLogPath"));
        } catch (java.io.IOException e) {
            throw new AssertionError("실패 목록 파일을 읽지 못했다", e);
        } finally {
            try { java.nio.file.Files.deleteIfExists(logFile); } catch (java.io.IOException ignored) { }
        }
    }

    @Test void transientFailureRetriesAndPersistsCompleteResponse() {
        server.expect(anything()).andRespond(withServerError());
        server.expect(anything()).andRespond(withSuccess("""
                {"data":{"content":[{"machineCode":"M1","totalQuantity":12,"totalWeight":250}]}}
                """, MediaType.APPLICATION_JSON));
        service.scheduledHourlySync();
        verify(repo).saveSnapshots(eq(List.of(new PetlangCollectionHourlyRepository.Snapshot("M1", 12, 250))), any());
        var calls = org.mockito.ArgumentCaptor.forClass(ApiCallAuditService.Call.class);
        verify(auditRepo, times(2)).start(any(), calls.capture(), any());
        assertEquals("PET_COLLECTION_HO", calls.getValue().jobCode());
        assertEquals(1, calls.getAllValues().get(0).attemptNo());
        assertEquals(2, calls.getAllValues().get(1).attemptNo());
        verify(auditRepo).finish(any(), any(), anyLong(), eq(false), eq(500), isNull(), anyString(), eq("HTTP 500"));
        verify(auditRepo).finish(any(), any(), anyLong(), eq(true), eq(200), eq(1), isNull(), isNull());
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"data\":{\"content\":[{\"machineCode\":\"M1\",\"totalQuantity\":3}]}}",
        "{\"data\":{\"content\":[{\"machineCode\":\"M1\",\"totalQuantity\":-1,\"totalWeight\":2}]}}",
        "{\"data\":{\"content\":[{\"machineCode\":\"M1\",\"totalQuantity\":1.5,\"totalWeight\":2}]}}",
        "{\"data\":{\"content\":[{\"machineCode\":\"M1\",\"totalQuantity\":1,\"totalWeight\":2},{\"machineCode\":\"M1\",\"totalQuantity\":2,\"totalWeight\":3}]}}"
    })
    void invalidResponseNeverOverwritesDbAndReleasesGuard(String body) {
        for (int i = 0; i < 3; i++) server.expect(anything()).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        service.scheduledHourlySync();
        verifyNoInteractions(repo);
        verify(auditRepo, times(3)).finish(any(), any(), anyLong(), eq(false), eq(200), isNull(), anyString(), anyString());
        assertFalse(((AtomicBoolean) ReflectionTestUtils.getField(service, "hourlyRunning")).get());
        server.verify();
    }

    @Test void exhaustedProviderFailuresKeepDb() {
        for (int i = 0; i < 3; i++) server.expect(anything()).andRespond(withServerError());
        service.scheduledHourlySync();
        verifyNoInteractions(repo);
        server.verify();
    }

    @Test void overlappingExecutionDoesNotCallProvider() {
        ((AtomicBoolean) ReflectionTestUtils.getField(service, "hourlyRunning")).set(true);
        service.scheduledHourlySync();
        verifyNoInteractions(repo);
        server.verify();
    }
}
