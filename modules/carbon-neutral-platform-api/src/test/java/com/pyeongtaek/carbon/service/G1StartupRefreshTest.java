package com.pyeongtaek.carbon.service;
import com.pyeongtaek.carbon.enums.BemsType;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import static org.mockito.Mockito.*;
class G1StartupRefreshTest {
    @Test void refreshesBothIndicatorDaysBeforeMonthlyBackfill() {
        G1BuildingSyncService service = mock(G1BuildingSyncService.class);
        doCallRealMethod().when(service).refreshOnStartup();
        LocalDate today = LocalDate.now();
        service.refreshOnStartup();
        var order = inOrder(service);
        for (var date : java.util.List.of(today.minusDays(1), today)) {
            for (var type : BemsType.values()) {
                order.verify(service).syncBemsStatHourly(date.format(DateTimeFormatter.BASIC_ISO_DATE), type.getCode());
            }
        }
        order.verify(service).backfillMissingMonthly();
        verify(service, times(12)).syncBemsStatHourly(anyString(), anyString());
    }
}
