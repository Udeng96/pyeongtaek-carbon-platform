package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.bems.BemsStatMonthlyRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnergyIndependenceServiceTest {

    @Test void currentYearRunsThroughTodayAndSharesTheStatisticsProductionQuery() {
        var g1 = mock(G1StatQueryService.class);
        var bems = mock(BemsStatMonthlyRepository.class);
        when(g1.krems("mo", "pv", "202601", "202609")).thenReturn(List.of(
                Map.of("plant_seq", 1, "sum_dt", "2026-08-01T00:00:00", "pow_gen", new BigDecimal("250000000")),
                Map.of("plant_seq", 1, "sum_dt", "2026-09-01T00:00:00", "pow_gen", new BigDecimal("750000000"))));
        when(bems.sumPyeongtaekValByYearMonthRange("202601", "202609")).thenReturn(new BigDecimal("10000000"));
        try (var dates = mockStatic(HomeYear.class, CALLS_REAL_METHODS)) {
            dates.when(HomeYear::today).thenReturn(LocalDate.of(2026, 9, 15));
            var result = new EnergyIndependenceService(g1, bems).getStats(null);
            // 1 GWh 생산 / 10 GWh 소비 → 9.6 TJ / 96 TJ
            assertEquals(new BigDecimal("9.600"), result.get("production"));
            assertEquals(new BigDecimal("10.00"), result.get("rate"));
        }
    }

    @Test void pastYearsCoverTheWholeYear() {
        var g1 = mock(G1StatQueryService.class);
        var bems = mock(BemsStatMonthlyRepository.class);
        when(g1.krems("mo", "pv", "202501", "202512")).thenReturn(List.of());
        when(bems.sumPyeongtaekValByYearMonthRange("202501", "202512")).thenReturn(BigDecimal.ZERO);
        try (var dates = mockStatic(HomeYear.class, CALLS_REAL_METHODS)) {
            dates.when(HomeYear::today).thenReturn(LocalDate.of(2026, 9, 15));
            var result = new EnergyIndependenceService(g1, bems).getStats(2025);
            assertNull(result.get("rate"));
            verify(g1).krems("mo", "pv", "202501", "202512");
        }
    }
}
