package com.pyeongtaek.carbon.utils;

import com.pyeongtaek.carbon.dto.ptsc.*;
import com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository;
import com.pyeongtaek.carbon.service.ApiCallAuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class HttpClientAuditTest {
    final ApiCollectionCallLogRepository repo = mock(ApiCollectionCallLogRepository.class);
    final RestClient.Builder builder = RestClient.builder();
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final HttpClient client = new HttpClient(RestClient.builder(), new ApiCallAuditService(repo));
    final ParameterizedTypeReference<PtscResponse<PtscPagedResult<Map<String,Object>>>> type = new ParameterizedTypeReference<>() {};
    final String success = "{\"resultCode\":\"200\",\"result\":{\"total_cnt\":1,\"list\":[{\"value\":10}]}}";

    HttpClientAuditTest() { ReflectionTestUtils.setField(client, "restClient", builder.build()); }

    @ParameterizedTest
    @ValueSource(strings = {"bems", "krems"})
    void logsUnauthorizedAsNAndRetryAsY(String system) {
        server.expect(anything()).andRespond(withSuccess("{\"resultCode\":\"401\"}", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess(success, MediaType.APPLICATION_JSON));
        var result = client.doGet("http://127.0.0.1:18090/api/"+system+"/v1/stat/{period}/{type}?searchDate={d}&pageNo={p}&pageSize={s}",
                () -> "private-token", () -> {}, type, "ho", "pv", "2026091000", 0, 200);
        assertEquals(1, result.getList().size());
        var calls = ArgumentCaptor.forClass(ApiCallAuditService.Call.class);
        var ids = ArgumentCaptor.forClass(UUID.class);
        verify(repo, times(2)).start(ids.capture(), calls.capture(), any());
        assertNotEquals(ids.getAllValues().get(0), ids.getAllValues().get(1));
        assertEquals(system.toUpperCase()+"_HO", calls.getAllValues().get(0).jobCode());
        assertEquals("http://127.0.0.1:18090/api/"+system+"/v1/stat/ho/pv", calls.getValue().url());
        assertEquals("2026091000", calls.getValue().parameters().get("searchDate"));
        assertEquals(1, calls.getAllValues().get(0).attemptNo());
        assertEquals(2, calls.getAllValues().get(1).attemptNo());
        verify(repo).finish(eq(ids.getAllValues().get(0)), any(), anyLong(), eq(false), eq(200), isNull(),
                eq("ProviderResultException"), eq("Provider resultCode=401"));
        verify(repo).finish(eq(ids.getAllValues().get(1)), any(), anyLong(), eq(true), eq(200), eq(1), isNull(), isNull());
        server.verify();
    }

    @Test void dailyCallsAreOutsideTheFourTargets() {
        server.expect(anything()).andRespond(withSuccess(success, MediaType.APPLICATION_JSON));
        client.doGet("http://127.0.0.1:18090/api/bems/v1/stat/da/electric", () -> "token", () -> {}, type);
        verifyNoInteractions(repo);
        server.verify();
    }

    @Test void unavailableProviderIsRecordedWithHttpCode() {
        server.expect(anything()).andRespond(withServerError());
        assertThrows(org.springframework.web.client.HttpServerErrorException.class,
                () -> client.doGet("http://127.0.0.1:18090/api/bems/v1/stat/ho/electric", () -> "token", () -> {}, type));
        verify(repo).finish(any(), any(), anyLong(), eq(false), eq(500), isNull(), anyString(), eq("HTTP 500"));
        server.verify();
    }
}
