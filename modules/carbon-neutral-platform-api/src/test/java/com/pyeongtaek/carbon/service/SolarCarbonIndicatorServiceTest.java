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

class SolarCarbonIndicatorServiceTest {
    final Clock clock = Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC);
    Map<String,Object> row(int seq, int cells, String wh) {
        var r = new HashMap<String,Object>(Map.of("plant_seq", seq, "cells", cells, "hours", cells, "total", new BigDecimal(wh)));
        return r;
    }
    @Test void workbookReductionAndMeanExcludeMissingButIncludeZero() throws Exception {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            Map<String,Object> p = call.getArgument(1);
            assertEquals(LocalDateTime.of(2026,9,10,0,0), p.get("start"));
            assertEquals(LocalDateTime.of(2026,9,10,1,0), p.get("end"));
            assertFalse(p.containsKey("seqs"));
            return List.of(row(1,1,"1000000"), row(2,1,"0"), row(3,0,"0"));
        });
        var service = new SolarCarbonIndicatorService(db, clock);
        var r = service.get(1);
        assertEquals(0, new BigDecimal("0.4594106").compareTo(r.carbonReduction().value()));
        assertEquals(0, new BigDecimal("0.2297053").compareTo(r.averageCarbonReduction().value()));
        assertEquals("READY", r.carbonReduction().status());
        assertEquals("PARTIAL", r.averageCarbonReduction().status());
        assertEquals(3, r.plantCount()); assertEquals(2, r.includedPlantCount());
        assertNull(service.get(3).carbonReduction().value());
        assertEquals(r.averageCarbonReduction(), service.get(3).averageCarbonReduction());
        assertEquals(r.carbonReduction().value(), BuildingCarbonIndicatorService.total(r.gasEmissions()));
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new com.pyeongtaek.carbon.controller.SolarCarbonIndicatorController(service)).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/krems/v1/carbon-indicators").param("plantSeq", "1"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.carbonReduction.value").value(0.4594106))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.averageCarbonReduction.value").value(0.2297053))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.ch4.unit").value("kgCH4"));
    }
    @Test void allMissingIsNotZeroAndOtherCityIsRejected() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(row(1,0,"0")));
        var service = new SolarCarbonIndicatorService(db, clock);
        assertNull(service.get(1).averageCarbonReduction().value());
        assertEquals(0, service.get(1).includedPlantCount());
        assertThrows(ResponseStatusException.class, () -> service.get(2));
    }
    @Test void usesLatestReceivedHourOfSelectedPlantLikeTheEnergyCard() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForObject(anyString(), anyMap(), eq(java.sql.Timestamp.class)))
            .thenReturn(java.sql.Timestamp.valueOf("2026-09-10 09:00:00"));
        when(db.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            Map<String,Object> params = call.getArgument(1);
            // 09시 버킷까지 = 00~09시 10개 구간
            assertEquals(LocalDateTime.of(2026, 9, 10, 10, 0), params.get("end"));
            return List.of(row(1, 10, "1000"));
        });
        var result = new SolarCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-10T03:46:00Z"), ZoneOffset.UTC)).get(1);
        assertEquals(9, result.throughHour());
        assertEquals("READY", result.carbonReduction().status());
    }

}
