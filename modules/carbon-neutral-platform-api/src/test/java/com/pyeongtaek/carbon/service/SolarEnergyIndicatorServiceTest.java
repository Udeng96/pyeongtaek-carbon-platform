package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SolarEnergyIndicatorServiceTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-09-09T01:30:00Z"), ZoneOffset.UTC);
    private Map<String,Object> row(int seq, String day, int cells, String total) {
        var row = new HashMap<String,Object>();
        row.put("plant_seq", seq); row.put("day", day); row.put("cells", cells); row.put("hours", cells);
        row.put("total", total == null ? null : new BigDecimal(total));
        return row;
    }
    @Test void sumsIntervalWhAsKwhAndComparesTheSameHours() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenAnswer(call -> {
            Map<String,Object> params = call.getArgument(1);
            assertEquals(11, params.get("hourCount"));
            assertEquals(LocalDateTime.of(2026,9,9,0,0), params.get("start"));
            return List.of(row(1,"2026-09-09",11,"120000"),row(1,"2026-09-08",11,"100000"),
                row(2,"2026-09-09",11,"360000"),row(2,"2026-09-08",11,"300000"));
        });
        var result = new SolarEnergyIndicatorService(db,clock).get(1,List.of(1,2),"today");
        assertEquals(0, new BigDecimal("120").compareTo(result.production().value()));
        assertEquals(new BigDecimal("20.00"),result.changePercent().value());
        assertEquals(new BigDecimal("25.00"),result.productionSharePercent().value());
        assertEquals(0, new BigDecimal("240").compareTo(result.scopeAverageProduction().value()));
        assertEquals("READY",result.scopeAverageProduction().status());
        assertEquals("kWh",result.unit()); assertEquals(10,result.throughHour());
    }
    @Test void missingIsNotZeroAndPartialIntervalsRetainSignedValues() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            row(1,"2026-09-09",2,"-197"),row(1,"2026-09-08",11,"0"),
            row(2,"2026-09-09",0,null),row(2,"2026-09-08",0,null)));
        var service = new SolarEnergyIndicatorService(db,clock);
        var r = service.get(1,List.of(1,2),"today");
        assertEquals("PARTIAL",r.production().status());
        assertEquals(new BigDecimal("-0.197"),r.production().value());
        assertEquals("ZERO_BASELINE",r.changePercent().status());
        // 미수신 발전소(2)는 평균 분모에서 빠지고 범위가 불완전하므로 PARTIAL
        assertEquals(new BigDecimal("-0.197"),r.scopeAverageProduction().value());
        assertEquals("PARTIAL",r.scopeAverageProduction().status());
        assertNull(service.get(2,List.of(1,2),"today").production().value());
    }
    @Test void usesLatestReceivedHourForBothDaysInsteadOfUnreceivedCurrentHour() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForObject(anyString(), anyMap(), eq(java.sql.Timestamp.class)))
            .thenReturn(java.sql.Timestamp.valueOf("2026-09-09 09:00:00"));
        when(db.queryForList(anyString(),anyMap())).thenAnswer(call -> {
            Map<String,Object> params = call.getArgument(1);
            assertEquals(10,params.get("hourCount"));
            return List.of(row(1,"2026-09-09",10,"2000"),row(1,"2026-09-08",10,"1000"));
        });
        var result = new SolarEnergyIndicatorService(db,clock).get(1,List.of(1),"today");
        assertEquals(9,result.throughHour());
        assertEquals("READY",result.changePercent().status());
        assertEquals(new BigDecimal("100.00"),result.changePercent().value());
    }
    @Test void rejectsInvalidScopeAndSeparatesZeroFromMissing() {
        var db = mock(NamedParameterJdbcTemplate.class);
        assertThrows(ResponseStatusException.class,()->new SolarEnergyIndicatorService(db,clock).get(1,List.of(2),"today"));
        verifyNoInteractions(db);
        assertEquals("ZERO_DENOMINATOR",SolarEnergyIndicatorService.share(BigDecimal.ZERO,BigDecimal.ZERO,true).status());
        assertEquals(BigDecimal.ZERO,SolarEnergyIndicatorService.change(BigDecimal.ZERO,BigDecimal.ZERO,true).value());
    }
}
