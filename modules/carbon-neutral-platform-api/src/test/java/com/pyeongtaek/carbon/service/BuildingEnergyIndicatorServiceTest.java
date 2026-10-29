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

class BuildingEnergyIndicatorServiceTest {
    private Map<String,Object> row(String code, String day, int cells, String total) {
        var r = new HashMap<String,Object>();
        r.put("complex_code",code); r.put("val_date",day); r.put("numeric_cells",cells);
        r.put("total",new BigDecimal(total)); return r;
    }
    @Test void partialBuildingPreservesKnownZeroAndMarksScopePartial() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            row("A","20260909",66,"0"),row("A","20260908",66,"0"),
            row("B","20260909",55,"0"),row("B","20260908",66,"10")));
        var s=new BuildingEnergyIndicatorService(db,Clock.fixed(Instant.parse("2026-09-09T01:30:00Z"),ZoneOffset.UTC));
        var r=s.get("A",List.of("A","B"));
        assertEquals(0,r.consumption().value().signum());
        assertEquals(0,r.changePercent().value().signum());
        assertEquals(0,r.scopeConsumption().value().signum());
        assertEquals("PARTIAL",r.scopeConsumption().status());
        assertEquals("ZERO_DENOMINATOR",r.consumptionSharePercent().status());
        assertEquals(1,r.completeBuildingCount()); assertEquals(10,r.throughHour());
    }
    @Test void completeScopeReturnsShareAndUsesKoreanDateAtMidnight() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenAnswer(call -> {
            Map<String,Object> p=call.getArgument(1);
            assertEquals("20260910",p.get("today")); assertEquals(List.of("val_0"),p.get("hours"));
            assertFalse(p.containsKey("codes"));
            return List.of(row("A","20260910",6,"25"),row("A","20260909",6,"50"),
                row("B","20260910",6,"75"),row("B","20260909",6,"50"));
        });
        var s=new BuildingEnergyIndicatorService(db,Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"),ZoneOffset.UTC));
        var r=s.get("A",List.of("A"));
        assertEquals(2, r.buildingCount());
        assertEquals("kWh", r.unit());
        assertEquals(new BigDecimal("25.00"),r.consumptionSharePercent().value());
        assertEquals(0, new BigDecimal("50").compareTo(r.scopeAverageConsumption().value()));
        assertEquals("READY",r.scopeAverageConsumption().status());
        assertEquals(new BigDecimal("-50.00"),r.changePercent().value());
    }
    @Test void rejectsSelectedBuildingOutsideFilteredScope() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of());
        assertThrows(ResponseStatusException.class,()->new BuildingEnergyIndicatorService(db).get("outside",null));
    }
    @Test void partialPositiveReadingsContributeToTotalAndShare() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            row("A","20260909",55,"10"),row("A","20260908",66,"5"),
            row("B","20260909",66,"30"),row("B","20260908",66,"15"),
            row("C","20260909",0,"0"),row("C","20260908",0,"0")));
        var s=new BuildingEnergyIndicatorService(db,Clock.fixed(Instant.parse("2026-09-09T01:30:00Z"),ZoneOffset.UTC));
        var r=s.get("A",null);
        assertEquals(new BigDecimal("10"),r.consumption().value());
        assertEquals("PARTIAL",r.consumption().status());
        assertEquals(new BigDecimal("40"),r.scopeConsumption().value());
        assertEquals("kWh", r.unit());
        assertEquals(new BigDecimal("25.00"),r.consumptionSharePercent().value());
        assertEquals("PARTIAL",r.consumptionSharePercent().status());
        assertEquals("PARTIAL",r.changePercent().status());
        assertNull(s.get("C",null).consumption().value());
    }
    @Test void allMissingReturnsNoTotal() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            row("A","20260909",0,"0"),row("A","20260908",0,"0")));
        var r=new BuildingEnergyIndicatorService(db,Clock.fixed(Instant.parse("2026-09-09T01:30:00Z"),ZoneOffset.UTC)).get("A",null);
        assertNull(r.consumption().value()); assertNull(r.scopeConsumption().value());
    }
    @Test void preservesIncomingKwhWithoutDivisionOrChangingRatios() {
        var db=mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(),anyMap())).thenReturn(List.of(
            row("A","20260909",66,"11307584.95"),row("A","20260908",66,"21568905.3")));
        var r=new BuildingEnergyIndicatorService(db,Clock.fixed(Instant.parse("2026-09-09T01:30:00Z"),ZoneOffset.UTC)).get("A",null);
        assertEquals(new BigDecimal("11307584.95"),r.consumption().value());
        assertEquals(new BigDecimal("21568905.3"),r.previousConsumption().value());
        assertEquals(r.consumption().value(),r.scopeConsumption().value());
        assertEquals(new BigDecimal("100.00"),r.consumptionSharePercent().value());
        assertEquals(new BigDecimal("-47.57"),r.changePercent().value());
        assertEquals("VERIFIED_SOURCE_UNIT",r.unitStatus());
    }
    @Test void zeroDenominatorAndMissingValuesAreDistinct() {
        assertEquals("ZERO_DENOMINATOR",BuildingEnergyIndicatorService.share(BigDecimal.ZERO,BigDecimal.ZERO).status());
        assertEquals("INCOMPLETE",BuildingEnergyIndicatorService.share(null,BigDecimal.TEN).status());
        assertEquals("ZERO_BASELINE",BuildingEnergyIndicatorService.change(BigDecimal.TEN,BigDecimal.ZERO).status());
    }
}
