package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.controller.CirculationStatsController;
import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionDaily;
import com.pyeongtaek.carbon.repository.petlang.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PetCollectionTotalsTest {
    private final PetlangCollectionMonthlyRepository monthly = mock(PetlangCollectionMonthlyRepository.class);
    private final PetlangCollectionDailyRepository daily = mock(PetlangCollectionDailyRepository.class);
    private final PetlangCollectionHourlyRepository hourly = mock(PetlangCollectionHourlyRepository.class);
    private final PetlangMachineRepository machines = mock(PetlangMachineRepository.class);
    private final RestClient.Builder provider = mock(RestClient.Builder.class);
    private final PetlangCollectionSyncService home = new PetlangCollectionSyncService(
            daily, monthly, provider, mock(ApiCallAuditService.class), hourly);
    private final CirculationStatsController stats = new CirculationStatsController(machines, daily, monthly);

    private static Map<String, Object> month(String ym, long qty, long grams) {
        return Map.of("machine_code", "M1", "ym", ym, "quantity", qty, "weight_g", grams, "carbon_reduction_tco2eq", PetCollectionCalculation.co2Reduction(grams));
    }

    @Test void homeAndAnnualUseOnlyStoredMonthsWithoutDailyOrHourlyFallback() {
        LocalDate today = LocalDate.of(2026, 9, 28);
        when(monthly.totals("202601", "202612")).thenReturn(Map.of(
                "quantity", 2734456L, "weight_g", 58286411L, "records", 8L,
                "carbon_reduction_tco2eq", PetCollectionCalculation.co2Reduction(58286411L),
                "last_month", "202608", "last_synced_at", Timestamp.valueOf("2026-09-14 16:40:24")));
        when(monthly.monthlyTotalsByMachine(List.of("M1"), "202601", "202612"))
                .thenReturn(List.of(month("202608", 2734456L, 58286411L)));
        try (var dates = mockStatic(HomeYear.class, CALLS_REAL_METHODS)) {
            dates.when(HomeYear::today).thenReturn(today);
            var homeData = home.getYearlyTotalStats(null);
            var annual = stats.getCirculationStats("M1, M1", "2026", "2026", "yearly");
            assertEquals(2734456L, homeData.get("totalQuantity"));
            assertEquals("STORED_MONTHLY_SUM", homeData.get("aggregation"));
            assertEquals(LocalDate.of(2026, 8, 31), homeData.get("toDate"));
            assertEquals("2734456", ((Map<?,?>)annual.get("summary")).get("totalInput"));
            assertEquals(homeData.get("co2Reduction").toString(), ((Map<?,?>)annual.get("summary")).get("co2Reduction"));
            assertEquals("2734456", table(annual).get(0).get("d8"));
            assertEquals("0", table(annual).get(0).get("d9"));
            verifyNoInteractions(daily, hourly, provider);
        }
    }

    @Test void noStoredMonthDoesNotFallBackToDailyOrHourly() {
        when(monthly.totals("202701", "202712"))
                .thenReturn(Map.of("quantity", 0L, "weight_g", 0L, "records", 0L));
        when(monthly.monthlyTotalsByMachine(List.of("M1"), "202701", "202712")).thenReturn(List.of());
        try (var dates = mockStatic(HomeYear.class, CALLS_REAL_METHODS)) {
            dates.when(HomeYear::today).thenReturn(LocalDate.of(2027, 1, 1));
            var data = home.getYearlyTotalStats(null);
            assertEquals(0L, data.get("totalQuantity"));
            assertEquals("NO_DATA", data.get("status"));
            assertNull(data.get("toDate"));
            assertNull(data.get("lastSyncedAt"));
            assertEquals(Map.of("totalCollection", "0.0", "totalInput", "0", "co2Reduction", "0"),
                    stats.getCirculationStats("M1", "2027", "2027", "yearly").get("summary"));
            verifyNoInteractions(daily, hourly, provider);
        }
    }

    @Test void historicalAndMultiYearQueriesSelectTheRequestedMonthlyRange() {
        when(monthly.totals(any(), any())).thenReturn(Map.of("quantity", 0L, "weight_g", 0L, "records", 0L));
        when(monthly.monthlyTotalsByMachine(any(), any(), any())).thenReturn(List.of());
        try (var dates = mockStatic(HomeYear.class, CALLS_REAL_METHODS)) {
            dates.when(HomeYear::today).thenReturn(LocalDate.of(2026, 9, 28));
            home.getYearlyTotalStats(2025);
            stats.getCirculationStats("M1", "2025", "2025", "yearly");
            stats.getCirculationStats("M1", "2025", "2026", "yearly");
            verify(monthly).totals("202501", "202512");
            verify(monthly).monthlyTotalsByMachine(List.of("M1"), "202501", "202512");
            verify(monthly).monthlyTotalsByMachine(List.of("M1"), "202501", "202612");
            verifyNoInteractions(daily, hourly, provider);
        }
    }

    @Test void dailyAndMonthlyUseTheirOwnStoredTables() {
        LocalDate day = LocalDate.of(2026, 3, 1);
        var row = new PetlangCollectionDaily("M2", day, 27, 5427, PetCollectionCalculation.co2Reduction(5427), null);
        when(daily.findByMachineCodeInAndCollectionDateBetween(List.of("M2"), day, day)).thenReturn(List.of(row));
        var dailyExpected = Map.of("totalCollection", "5.4", "totalInput", "27", "co2Reduction", PetCollectionCalculation.co2Reduction(5427).toPlainString());
        assertEquals(dailyExpected, stats.getCirculationStats("M2", "2026-03-01", "2026-03-01", "daily").get("summary"));
        verifyNoInteractions(monthly, hourly, provider);
        clearInvocations(daily);
        when(monthly.monthlyTotalsByMachine(List.of("M2"), "202603", "202603")).thenReturn(List.of(
            Map.of("machine_code", "M2", "ym", "202603", "quantity", 100L, "weight_g", 20000L,
                   "carbon_reduction_tco2eq", PetCollectionCalculation.co2Reduction(20000))));
        var data = stats.getCirculationStats("M2", "2026-03", "2026-03", "monthly");
        assertEquals("100", ((Map<?, ?>)data.get("summary")).get("totalInput"));
        assertEquals("100", table(data).get(0).get("d3"));
        assertEquals(List.of("202603"), data.get("chartLabels"));
        verifyNoInteractions(daily, hourly, provider);
    }

    @Test void emptySelectionReturnsZeroWithoutLoadingAnyData() {
        var data = stats.getCirculationStats(" , ", "2026", "2026", "yearly");
        assertEquals(Map.of("totalCollection", "0", "totalInput", "0", "co2Reduction", "0"), data.get("summary"));
        assertEquals(List.of(), data.get("chartData"));
        assertEquals(List.of(), data.get("tableRows"));
        verifyNoInteractions(machines, monthly, daily, hourly, provider);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, String>> table(Map<String, Object> response) {
        return (List<Map<String, String>>) response.get("tableRows");
    }
}
