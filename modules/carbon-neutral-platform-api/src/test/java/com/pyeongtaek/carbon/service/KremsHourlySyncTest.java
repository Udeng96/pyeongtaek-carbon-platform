package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.utils.PtscClient;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class KremsHourlySyncTest {
    final PtscClient client=mock(PtscClient.class);
    final NamedParameterJdbcTemplate db=mock(NamedParameterJdbcTemplate.class);
    final PlatformTransactionManager manager=mock(PlatformTransactionManager.class);
    final TransactionStatus transaction=mock(TransactionStatus.class);
    final LocalDate day=LocalDate.of(2026,9,8);
    final SolarHourlyIngestionService sync=new SolarHourlyIngestionService(client,db,
        new TransactionTemplate(manager),new ObjectMapper(),Clock.fixed(Instant.parse("2026-09-09T05:00:00Z"),ZoneId.of("Asia/Seoul")));

    @Test void missingPageRecordsFailureWithoutWritingReadings() {
        when(client.getKremsStats("ho","pv","2026090800",0,200))
            .thenReturn(new PagedResult<>(2,List.of(Map.of("plant_seq",698))));
        when(client.getKremsStats("ho","pv","2026090800",1,200))
            .thenReturn(new PagedResult<>(2,List.of()));
        sync.sync(day);
        verify(db).update(contains("INSERT INTO g1.krems_hourly_sync_status"),anyMap());
        verify(db).update(contains("UPDATE g1.krems_hourly_sync_status"),argThat((Map<String,?> p)->"FAILED".equals(p.get("status"))));
        verify(db,never()).batchUpdate(anyString(),any(Map[].class));
    }
    @Test void emptySourceIsPartialAndDoesNotEraseReadings() {
        when(client.getKremsStats("ho","pv","2026090800",0,200)).thenReturn(new PagedResult<>(0,List.of()));
        when(db.queryForList(anyString(),anyMap(),eq(Integer.class))).thenReturn(List.of(1,2));
        when(manager.getTransaction(any())).thenReturn(transaction);
        sync.sync(day);
        verify(db).update(contains("UPDATE g1.krems_hourly_sync_status"),argThat((Map<String,?> p)->
            "PARTIAL".equals(p.get("status")) && Integer.valueOf(48).equals(p.get("missing"))));
        verify(db,never()).batchUpdate(anyString(),any(Map[].class));
        verify(manager).commit(transaction);
    }
    @Test void failedMergeRollsBackBeforeRecordingFailure() {
        when(client.getKremsStats("ho","pv","2026090800",0,200)).thenReturn(new PagedResult<>(1,
            List.of(Map.of("plant_seq",698,"sum_dt","2026-09-08 13:00:00","pow_gen","1200"))));
        when(db.queryForList(anyString(),anyMap(),eq(Integer.class))).thenReturn(List.of(698));
        when(manager.getTransaction(any())).thenReturn(transaction);
        when(db.batchUpdate(anyString(),any(Map[].class))).thenThrow(new IllegalStateException("simulated write failure"));
        sync.sync(day);
        verify(manager).rollback(transaction);
        verify(manager,never()).commit(any());
        verify(db).update(contains("UPDATE g1.krems_hourly_sync_status"),argThat((Map<String,?> p)->"FAILED".equals(p.get("status"))));
    }
    @Test void changedTotalNeverReturnsPartialPages() {
        when(client.getKremsStats("ho","pv","2026090800",0,200)).thenReturn(new PagedResult<>(2,List.of(Map.of("plant_seq",698))));
        when(client.getKremsStats("ho","pv","2026090800",1,200)).thenReturn(new PagedResult<>(3,List.of(Map.of("plant_seq",697))));
        assertThrows(IllegalStateException.class,()->sync.fetchPages("2026090800"));
        verifyNoInteractions(db);
    }
    @Test void allPagesAreFetchedIncludingPlantsAfterFirst200() {
        var first=new ArrayList<Map<String,Object>>();
        for(int i=0;i<200;i++) first.add(Map.of("plant_seq",i));
        when(client.getKremsStats("ho","pv","2026090800",0,200)).thenReturn(new PagedResult<>(212,first));
        var last=new ArrayList<Map<String,Object>>();
        for(int i=200;i<212;i++) last.add(Map.of("plant_seq",i));
        when(client.getKremsStats("ho","pv","2026090800",1,200)).thenReturn(new PagedResult<>(212,last));
        assertEquals(212,sync.fetchPages("2026090800").size());
    }
}
