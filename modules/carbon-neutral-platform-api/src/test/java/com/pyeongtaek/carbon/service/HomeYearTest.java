package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.MediaType;
import com.pyeongtaek.carbon.repository.bems.BemsStatMonthlyRepository;
import com.pyeongtaek.carbon.repository.petlang.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.Map;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class HomeYearTest {
    @Test void citizenUsesWholeRequestedYearAndKeepsCurrentYearDefault() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForMap(anyString(), anyMap())).thenAnswer(call -> {
            Map<String, Object> params = call.getArgument(1);
            assertEquals(LocalDateTime.of(2023, 1, 1, 0, 0), params.get("start"));
            assertEquals(LocalDateTime.of(2023, 12, 31, 23, 59, 59, 999999000), params.get("now"));
            return Map.of("citizen_count", 0L, "total_rewards", BigDecimal.ZERO);
        });
        var service = new CitizenParticipationService(db,
                Clock.fixed(Instant.parse("2026-09-10T01:00:00Z"), ZoneOffset.UTC));
        assertEquals(2023, service.getStats(2023).year());
    }

    @Test void energyQueriesOnlyRequestedYear() {
        var production = mock(G1StatQueryService.class);
        var consumption = mock(BemsStatMonthlyRepository.class);
        when(consumption.sumPyeongtaekValByYearMonthRange("202301", "202312")).thenReturn(BigDecimal.ZERO);
        var result = new EnergyIndependenceService(production, consumption).getStats(2023);
        verify(production).krems("mo", "pv", "202301", "202312");
        verify(consumption).sumPyeongtaekValByYearMonthRange("202301", "202312");
        assertEquals(2023, result.get("year"));
        assertNull(result.get("rate"));
    }

    @Test void healthDoesNotUseCurrentDevicesForHistoricalYear() {
        var devices = mock(DeviceHealthService.class);
        var result = new DataHealthService(devices).getStats(2023);
        assertEquals("NO_HISTORY", result.get("status"));
        assertNull(result.get("total"));
        verifyNoInteractions(devices);
    }

    @Test void petHomeReadsRequestedYearFromDbWithoutCallingProvider() {
        var monthly = mock(PetlangCollectionMonthlyRepository.class);
        var hourly = mock(PetlangCollectionHourlyRepository.class);
        when(monthly.totals("202301", "202312"))
                .thenReturn(Map.of("quantity", 10L, "weight_g", 1000000L, "records", 1L, "carbon_reduction_tco2eq", new java.math.BigDecimal("2.7641552")));
        var builder = mock(RestClient.Builder.class);
        var service = new PetlangCollectionSyncService(mock(PetlangCollectionDailyRepository.class),
                monthly, builder, mock(ApiCallAuditService.class), hourly);
        var result = service.getYearlyTotalStats(2023);
        assertEquals(10L, result.get("totalQuantity"));
        assertEquals(1000.0, result.get("totalWeightKg"));
        assertEquals(new java.math.BigDecimal("2.7641552"), result.get("co2Reduction"));
        assertEquals("DB", result.get("source"));
        assertEquals("STORED", result.get("status"));
        verifyNoInteractions(builder, hourly);
    }
}
