package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class G1StatQueryServiceTest {

    private static Map<String, Object> row(int seq, String sumDt, String wh) {
        return Map.of("plant_seq", seq, "sum_dt", sumDt, "pow_gen", new BigDecimal(wh));
    }

    @Test void monthlyRangeNeverFillsMissingMonthsFromHourly() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(contains("krems_stat_monthly"), anyMap()))
                .thenReturn(List.of(row(698, "2026-08-01T00:00:00", "100000")));
        var rows = new G1StatQueryService(db).krems("mo", "pv", "202608", "202609");
        assertEquals(1, rows.size());
        assertEquals(new BigDecimal("100000"), rows.get(0).get("pow_gen"));
        verify(db, never()).queryForList(contains("hourly"), anyMap());
        verify(db, never()).queryForList(contains("daily"), anyMap());
    }

    @Test void dailyRangeReadsDailyRowsWithoutHourlyFallback() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(contains("krems_stat_daily"), anyMap())).thenAnswer(call -> {
            Map<String, Object> p = call.getArgument(1);
            assertEquals(LocalDateTime.of(2026, 9, 13, 0, 0), p.get("from"));
            assertEquals(LocalDateTime.of(2026, 9, 15, 0, 0), p.get("to"));
            return List.of();
        });
        assertTrue(new G1StatQueryService(db).krems("da", "pv", "20260913", "20260914").isEmpty());
        verify(db, never()).queryForList(contains("hourly"), anyMap());
    }

    @Test void bemsDailyRangeUsesStoredDailyRowsAndInclusiveDateStrings() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(contains("bems_stat_daily"), anyMap())).thenAnswer(call -> {
            Map<String, Object> p = call.getArgument(1);
            assertEquals("20260618", p.get("from"));
            assertEquals("20260915", p.get("to"));
            assertEquals("gas", p.get("t"));
            return List.of();
        });
        assertTrue(new G1StatQueryService(db).bems("da", "gas", "20260618", "20260915").isEmpty());
        verify(db, never()).queryForList(contains("hourly"), anyMap());
    }

    @Test void rejectsUnknownTypesPeriodsAndDates() {
        var s = new G1StatQueryService(mock(NamedParameterJdbcTemplate.class));
        assertThrows(ResponseStatusException.class, () -> s.bems("da", "solar", "20260914", "20260914"));
        assertThrows(ResponseStatusException.class, () -> s.bems("ho", "electric", "2026091410", "2026091410"));
        assertThrows(ResponseStatusException.class, () -> s.krems("da", "pv", "2026-09-14", "2026-09-14"));
        assertThrows(ResponseStatusException.class, () -> s.krems("ho", "pv", "20260914", "20260914"));
    }
    @ParameterizedTest
    @ValueSource(strings = {"da", "mo"})
    void independenceUsesSelectedPlantsOverPyeongtaekBuildingsOnly(String period) {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(contains("FROM g1.bems_complex"), anyMap())).thenReturn(
                List.of(Map.of("complex_code", "A")));
        when(db.queryForList(contains("krems_stat_"), anyMap())).thenReturn(List.of(
                row(1, "2026-08-01T00:00:00", "1000"), row(2, "2026-08-01T00:00:00", "3000")));
        when(db.queryForList(contains("bems_stat_"), anyMap())).thenAnswer(call -> {
            Map<String, Object> p = call.getArgument(1);
            // 6종 각각 조회되며 합산된다: electric 10000, 나머지 0 / null
            return "electric".equals(p.get("t"))
                    ? List.of(Map.of("complex_code", "A", "val_date", "202608", "val", new BigDecimal("10000")),
                              Map.of("complex_code", "OUTSIDE", "val_date", "202608", "val", new BigDecimal("90000")))
                    : List.of(Map.of("complex_code", "A", "val_date", "202608", "val", BigDecimal.ZERO));
        });
        var s = new G1StatQueryService(db);
        String date = "da".equals(period) ? "20260801" : "202608";
        var all = s.independence(period, date, date, List.of());
        assertEquals(new BigDecimal("4000"), all.get("productionWh"));
        assertEquals(new BigDecimal("10000"), all.get("consumptionKwh"));
        assertEquals(new BigDecimal("10000000"), all.get("consumptionWh"));
        assertEquals(new BigDecimal("0.04"), all.get("rate"));
        var one = s.independence(period, date, date, List.of(1));
        assertEquals(new BigDecimal("0.01"), one.get("rate"));
        verify(db, times(2)).queryForList(contains("addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'"), anyMap());
        when(db.queryForList(contains("FROM g1.bems_complex"), anyMap())).thenReturn(List.of());
        var noTarget = s.independence(period, date, date, List.of());
        assertEquals(BigDecimal.ZERO, noTarget.get("consumptionKwh"));
        assertNull(noTarget.get("rate"));
    }

}
