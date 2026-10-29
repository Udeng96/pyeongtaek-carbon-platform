package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository;
import com.pyeongtaek.carbon.repository.petlang.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PetStatusAuditTest {
    final RestClient.Builder builder = RestClient.builder().baseUrl("http://127.0.0.1:18090");
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final ApiCollectionCallLogRepository logs = mock(ApiCollectionCallLogRepository.class);
    final PetlangMachineStatusRepository statuses = mock(PetlangMachineStatusRepository.class);
    final PetlangSyncService service = new PetlangSyncService(mock(PetlangMachineRepository.class), statuses,
            builder, new ApiCallAuditService(logs));

    PetStatusAuditTest() {
        ReflectionTestUtils.setField(service, "restClient", builder.build());
        ReflectionTestUtils.setField(service, "baseUrl", "http://127.0.0.1:18090");
    }

    @Test void statusCallRecordsSuccess() {
        server.expect(requestTo("http://127.0.0.1:18090/api/partner/v1/machine-status?size=200"))
                .andRespond(withSuccess("{\"data\":{\"content\":[{\"machineCode\":\"M1\"}]}}", MediaType.APPLICATION_JSON));
        service.scheduledStatusSync();
        verify(logs).start(any(), argThat(c -> c.jobCode().equals("PET_STATUS")), any());
        verify(logs).finish(any(), any(), anyLong(), eq(true), eq(200), eq(1), isNull(), isNull());
        server.verify();
    }

    @Test void statusFailureIsRecordedEvenThoughSchedulerCatchesIt() {
        server.expect(anything()).andRespond(withServerError());
        service.scheduledStatusSync();
        verify(logs).finish(any(), any(), anyLong(), eq(false), eq(500), isNull(), anyString(), eq("HTTP 500"));
        verifyNoInteractions(statuses);
        server.verify();
    }
}
