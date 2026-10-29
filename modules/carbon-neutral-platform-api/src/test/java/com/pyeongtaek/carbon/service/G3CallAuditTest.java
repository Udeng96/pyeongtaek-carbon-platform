package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.entity.g3.G3Device;
import com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository;
import com.pyeongtaek.carbon.repository.g3.G3DeviceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class G3CallAuditTest {
    final RestClient.Builder builder=RestClient.builder().baseUrl("http://127.0.0.1:18090");
    final MockRestServiceServer server=MockRestServiceServer.bindTo(builder).build();
    final ApiCollectionCallLogRepository logs=mock(ApiCollectionCallLogRepository.class);
    final G3DeviceRepository devices=mock(G3DeviceRepository.class);
    final NamedParameterJdbcTemplate jdbc=mock(NamedParameterJdbcTemplate.class);
    final G3SyncService service=new G3SyncService(devices,jdbc,new ObjectMapper(),builder,new ApiCallAuditService(logs));
    final G3Device device=G3Device.builder().dvcPkId("G3-CC-01").dvcNm("1호기").build();
    G3CallAuditTest() {
        ReflectionTestUtils.setField(service,"restClient",builder.build());
        ReflectionTestUtils.setField(service,"baseUrl","http://127.0.0.1:18090");
        ReflectionTestUtils.setField(service,"clientCd","ESE");
        ReflectionTestUtils.setField(service,"siteCd","PYT");
        ReflectionTestUtils.setField(service,"rawWindowHours",48);
    }
    @Test void devicesAuditedAndStoredIncludingOperatingModel() {
        server.expect(anything()).andRespond(withSuccess("{\"responseCode\":\"2000\",\"count\":0,\"data\":[{\"dvcPkId\":\"G3-CC-01\",\"modelId\":\"CARBON_DEVICE_01\"}]}",MediaType.APPLICATION_JSON));
        assertEquals("CARBON_DEVICE_01",service.syncDevices().get(0).getModelId());
        verify(logs).start(any(),argThat(c->c.jobCode().equals("G3_DEVICES") && !c.parameters().containsKey("API-KEY")),any());
        verify(logs).finish(any(),any(),anyLong(),eq(true),eq(200),eq(1),isNull(),isNull());
        verify(devices).saveAll(any()); server.verify();
    }
    @Test void emptyMeasurementResponseIsSuccessfulZeroWithoutInserts() {
        server.expect(anything()).andRespond(withSuccess("{\"responseCode\":\"2000\",\"data\":[{},{},{}]}",MediaType.APPLICATION_JSON));
        assertEquals(0,service.syncRawData(device));
        verify(logs).finish(any(),any(),anyLong(),eq(true),eq(200),eq(0),isNull(),isNull());
        verifyNoInteractions(jdbc); server.verify();
    }
    @Test void actualPointsCountedAndJsonStringStoredAsObjectWithReportDate() throws Exception {
        var json=new ObjectMapper();
        var payload="{\"report_date\":\"20260921\",\"daily_total_capture_amount_mmol\":\"40.00\"}";
        var body=java.util.Map.of("responseCode","2000","count",0,"data",java.util.List.of(java.util.Map.of("streamNm","탄소포집데이터","data",java.util.List.of(java.util.List.of(1790137706014L,payload)))));
        server.expect(anything()).andRespond(withSuccess(json.writeValueAsString(body),MediaType.APPLICATION_JSON));
        when(jdbc.update(anyString(),any(SqlParameterSource.class))).thenReturn(1);
        assertEquals(1,service.syncRawData(device));
        verify(logs).start(any(),argThat(c->c.jobCode().equals("G3_RAW_HO") && c.parameters().get("deviceId").equals("G3-CC-01")),any());
        verify(logs).finish(any(),any(),anyLong(),eq(true),eq(200),eq(1),isNull(),isNull());
        var captor=org.mockito.ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc).update(contains("IS DISTINCT FROM"),captor.capture());
        var stored=json.readTree(captor.getValue().getValue("payload").toString());
        assertTrue(stored.isObject()); assertEquals("20260921",stored.get("report_date").asText());
        assertEquals(java.time.LocalDateTime.of(2026,9,23,13,28,26,14000000),captor.getValue().getValue("at"));
        server.verify();
    }
    @Test void httpFailureAuditedAndNotStored() {
        server.expect(anything()).andRespond(withServerError());
        service.syncRawData(device);
        verify(logs).finish(any(),any(),anyLong(),eq(false),eq(500),isNull(),anyString(),eq("HTTP 500"));
        verifyNoInteractions(jdbc);server.verify();
    }
    @Test void providerFailureWithHttp200AuditedAsFailure() {
        server.expect(anything()).andRespond(withSuccess("{\"responseCode\":\"4103\",\"data\":[]}",MediaType.APPLICATION_JSON));
        service.syncRawData(device);
        verify(logs).finish(any(),any(),anyLong(),eq(false),eq(200),isNull(),anyString(),eq("Provider resultCode=4103"));
        verifyNoInteractions(jdbc);server.verify();
    }
    @Test void malformedLaterPointPreventsPartialImport() {
        server.expect(anything()).andRespond(withSuccess("{\"responseCode\":\"2000\",\"data\":[{\"streamNm\":\"capture\",\"data\":[[1790137706014,40],[1790137706015,\"bad-json\"]]}]}",MediaType.APPLICATION_JSON));
        service.syncRawData(device);
        verify(logs).finish(any(),any(),anyLong(),eq(false),eq(200),isNull(),anyString(),anyString());
        verifyNoInteractions(jdbc);server.verify();
    }
    @Test void previewGuardsManualAndScheduledCalls() {
        ReflectionTestUtils.setField(service,"readOnlyPreview",true);
        service.sync();service.syncDevices();service.syncRawData(device);
        verifyNoInteractions(logs,jdbc,devices);
    }
    @Test void firstCollectionRequestsThirtySeparateDaysButExistingHistoryUsesRecentWindow() {
        var scheduled=spy(service);
        doReturn(java.util.List.of(device)).when(scheduled).syncDevices();
        when(jdbc.queryForObject(anyString(),anyMap(),eq(Boolean.class))).thenReturn(false);
        doReturn(0).when(scheduled).syncRawData(eq(device),anyString(),anyString());
        scheduled.sync();
        verify(scheduled,times(30)).syncRawData(eq(device),anyString(),anyString());
        verify(scheduled,never()).syncRawData(device);
    }
    @Test void existingHistoryUsesOnlyRecentCollection() {
        var scheduled=spy(service);
        doReturn(java.util.List.of(device)).when(scheduled).syncDevices();
        when(jdbc.queryForObject(anyString(),anyMap(),eq(Boolean.class))).thenReturn(true);
        doReturn(0).when(scheduled).syncRawData(device);
        scheduled.sync();
        verify(scheduled).syncRawData(device);
        verify(scheduled,never()).syncRawData(eq(device),anyString(),anyString());
    }
    @Test void scheduleIsHourlyAndStartupDoesNotFetch() throws Exception {
        var scheduled=G3SyncService.class.getMethod("sync").getAnnotation(Scheduled.class);
        assertEquals("${g3.sync-cron:0 0 * * * *}",scheduled.cron());assertEquals("Asia/Seoul",scheduled.zone());
        ReflectionTestUtils.setField(service,"apiKey","test-key");
        service.init();verifyNoInteractions(logs,jdbc,devices);
    }
}
