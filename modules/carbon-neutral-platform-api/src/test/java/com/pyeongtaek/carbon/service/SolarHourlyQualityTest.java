package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SolarHourlyQualityTest {
    static final LocalDate DAY=LocalDate.of(2026,9,8);
    static Map<String,Object> row(int plant,int hour,String generation,String counter) {
        var row=new HashMap<String,Object>();
        row.put("plant_seq",plant); row.put("sum_dt",DAY.atTime(hour,0).toString());
        row.put("pow_gen",generation); row.put("pow_accum_gen",counter);
        return row;
    }
    @Test void detectsWholeMissingPlantAndMissingHour() {
        var r=SolarHourlyQuality.check(DAY,2,Set.of(1,2),List.of(row(1,0,"0","100")),Map.of());
        assertEquals("PARTIAL",r.status()); assertEquals(4,r.expected()); assertEquals(3,r.missing());
        assertEquals(Map.of("1",List.of(1),"2",List.of(0,1)),r.details().get("missingHoursByPlant"));
    }
    @Test void retainsTrueZeroAndConsistentNegativeCorrection() {
        var r=SolarHourlyQuality.check(DAY,3,Set.of(1),List.of(row(1,0,"0","100"),row(1,1,"10","110"),row(1,2,"-2","108")),Map.of());
        assertEquals("SUCCESS",r.status()); assertEquals(3,r.received());
        assertEquals(new BigDecimal("-2"),r.accepted().get(2).get("pow_gen"));
    }
    @Test void quarantinesCounterMismatch() {
        var r=SolarHourlyQuality.check(DAY,2,Set.of(1),List.of(row(1,0,"0","100"),row(1,1,"99","110")),Map.of());
        assertEquals("ANOMALOUS",r.status()); assertEquals(1,r.invalid()); assertEquals(1,r.received());
    }
    @Test void rejectsDuplicatesMalformedNumbersWrongDatesAndUnknownPlants() {
        var wrong=row(1,1,"1","101"); wrong.put("sum_dt",DAY.minusDays(1).atTime(1,0).toString());
        var r=SolarHourlyQuality.check(DAY,2,Set.of(1),List.of(row(1,0,"0","100"),row(1,0,"1","101"),row(1,1,"NaN","101"),wrong,row(2,0,"0","100")),Map.of());
        assertEquals("ANOMALOUS",r.status()); assertEquals(0,r.received()); assertEquals(5,r.invalid());
    }
    @Test void missingProductionDoesNotBecomeZeroAndCanRecover() {
        assertEquals("ANOMALOUS",SolarHourlyQuality.check(DAY,1,Set.of(1),List.of(row(1,0,null,"100")),Map.of()).status());
        assertEquals("SUCCESS",SolarHourlyQuality.check(DAY,1,Set.of(1),List.of(row(1,0,"0","100")),Map.of()).status());
    }
    @Test void comparesAcrossMidnightButNeverAcrossMissingHours() {
        var counters=Map.of(new SolarHourlyQuality.Key(1,DAY.atStartOfDay().minusHours(1)),new BigDecimal("100"));
        assertEquals("ANOMALOUS",SolarHourlyQuality.check(DAY,1,Set.of(1),List.of(row(1,0,"8","120")),counters).status());
        var r=SolarHourlyQuality.check(DAY,2,Set.of(1),List.of(row(1,1,"8","120")),counters);
        assertEquals("PARTIAL",r.status()); assertEquals(1,r.received());
    }
}
