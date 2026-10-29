package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SolarHourlyRecoveryServiceTest {
    private final LocalDate today = LocalDate.of(2026,9,9);

    @Test void recoversDaysMissedDuringDowntimeAndThePartiallyStoredLastDay() {
        var coverage = new TreeMap<LocalDate,Boolean>();
        coverage.put(today.minusDays(5),true);
        coverage.put(today.minusDays(4),false);
        assertEquals(List.of(today,today.minusDays(1),today.minusDays(2),today.minusDays(3),today.minusDays(4),today.minusDays(5)),
            SolarHourlyRecoveryService.datesToRecover(today,coverage));
    }
    @Test void recoversHistoricalGapsEvenWhenNewerDataAlreadyExistsAndSkipsCompleteDays() {
        var coverage = new TreeMap<LocalDate,Boolean>();
        coverage.put(today.minusDays(5),true);
        coverage.put(today.minusDays(3),true);
        coverage.put(today.minusDays(2),false);
        coverage.put(today.minusDays(1),true);
        coverage.put(today,false);
        assertEquals(List.of(today,today.minusDays(1),today.minusDays(2),today.minusDays(3),today.minusDays(4),today.minusDays(5)),
            SolarHourlyRecoveryService.datesToRecover(today,coverage));
    }
    @Test void retriesOldFailuresButSkipsOldSuccessfulDays() {
        var coverage = new TreeMap<LocalDate,Boolean>();
        for(int i=0;i<=10;i++) coverage.put(today.minusDays(i),true);
        coverage.put(today.minusDays(9),false);
        var dates=SolarHourlyRecoveryService.datesToRecover(today,coverage);
        assertEquals(8,dates.size());
        assertTrue(dates.contains(today.minusDays(9)));
        assertFalse(dates.contains(today.minusDays(8)));
    }
    @Test void emptyDatabaseUsesExistingInitialImportBoundary() {
        var dates = SolarHourlyRecoveryService.datesToRecover(today,new TreeMap<>());
        assertEquals(today,dates.get(0));
        assertEquals(LocalDate.of(2026,1,1),dates.get(dates.size()-1));
        assertEquals(today.getDayOfYear(),dates.size());
    }
    @Test void databaseCoveragePlansPartialHoursAndPassesTheProviderDateFormat() {
        var db = mock(NamedParameterJdbcTemplate.class);
        var sync = mock(G1BuildingSyncService.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            Map.of("day",java.sql.Date.valueOf("2026-09-06"),"plants",2L,"hours",48L),
            Map.of("day",java.sql.Date.valueOf("2026-09-07"),"plants",2L,"hours",47L)));
        var recovery = new SolarHourlyRecoveryService(db,sync,Clock.fixed(Instant.parse("2026-09-09T01:00:00Z"),ZoneOffset.UTC));
        try {
            recovery.recover();
            var order = inOrder(sync);
            order.verify(sync).syncKremsStatHourly("2026090900");
            order.verify(sync).syncKremsStatHourly("2026090800");
            order.verify(sync).syncKremsStatHourly("2026090700");
            order.verify(sync).syncKremsStatHourly("2026090600");
            order.verifyNoMoreInteractions();
        } finally { recovery.stop(); }
    }
}
