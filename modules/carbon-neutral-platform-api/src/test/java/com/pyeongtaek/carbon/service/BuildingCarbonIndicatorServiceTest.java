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

class BuildingCarbonIndicatorServiceTest {
    private static Map<String,Object> dbRow(Object... pairs) {
        var row = new HashMap<String,Object>();
        for (int i=0; i<pairs.length; i+=2) row.put((String)pairs[i],pairs[i+1]);
        return row;
    }
    private static BuildingCarbonIndicatorService.Component component(String type, BigDecimal kwh, int cells, int expected) {
        return BuildingCarbonIndicatorService.component(type, kwh, cells, expected);
    }
    @Test void workbookElectricExampleInKwh() {
        var result = component("electric", new BigDecimal("1000"), 1, 1);
        assertEquals(0, new BigDecimal("0.4594106").compareTo(result.emission()));
        assertEquals("READY", result.calculationStatus());
        assertEquals(0, new BigDecimal("0.4567").compareTo(result.gasEmissions().co2().value()));
        assertEquals(0, new BigDecimal("0.0036").compareTo(result.gasEmissions().ch4().value()));
        assertEquals(0, new BigDecimal("0.0085").compareTo(result.gasEmissions().n2o().value()));
        assertEquals(0, new BigDecimal("0.0000756").compareTo(result.gasEmissions().ch4().co2eqValue()));
        assertEquals(0, new BigDecimal("0.002635").compareTo(result.gasEmissions().n2o().co2eqValue()));
    }
    @Test void missingAndMeasuredZeroDiffer() {
        assertNull(component("electric", null, 0, 2).emission());
        assertNull(component("electric", null, 0, 2).gasEmissions().ch4().value());
        var zero = component("electric", BigDecimal.ZERO, 1, 2);
        assertEquals(0, zero.emission().signum());
        assertEquals("PARTIAL", zero.calculationStatus());
        assertEquals(0, zero.gasEmissions().n2o().co2eqValue().signum());
    }
    @Test void energyCardTotalIsTheElectricUsageWithWorkbookFactors() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            Map<String,Object> params = call.getArgument(1);
            assertEquals(BuildingCarbonIndicatorService.TYPES, params.get("types"));
            // Fixture: 14 hours expected, 13 electric readings received. 가스 행은 오지 않는다.
            return List.of(dbRow("complex_code", "2326", "stat_type", "electric",
                    "numeric_cells", 13, "total", new BigDecimal("19315.45695")));
        });
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-10T04:46:00Z"), ZoneOffset.UTC));
        var result = service.get("2326");
        assertEquals(new BigDecimal("19315.45695"), result.components().get(0).usage());
        assertEquals(0, new BigDecimal("19315.45695").multiply(new BigDecimal("0.0004594106")).compareTo(result.carbonEmission().value()));
        assertEquals("PARTIAL", result.carbonEmission().status());
        assertEquals("ALL_TYPES_WITH_WORKBOOK_ELECTRICITY_FACTORS", result.calculationBasis());
    }
    @Test void queryUsesKoreanDayAndPreservesMissingTotal() {
        var db = mock(NamedParameterJdbcTemplate.class);
        
        when(db.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            Map<String,Object> params = call.getArgument(1);
            assertEquals("20260910", params.get("date"));
            assertEquals(List.of("val_0"), params.get("hours"));
            return List.of(dbRow("complex_code", "2326", "numeric_cells", 0, "total", BigDecimal.ZERO));
        });
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC));
        var result = service.get("2326");
        assertNull(result.carbonEmission().value());
        assertEquals("NO_DATA", result.carbonEmission().status());
        assertEquals(1, result.components().size());
        assertNull(result.gasEmissions().co2().value());
        assertNull(result.gasEmissions().n2o().co2eqValue());
    }
    @Test void httpReturnsIndividualGasMassesAndTheirCo2Equivalents() throws Exception {
        var db = mock(NamedParameterJdbcTemplate.class);
        
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
                dbRow("complex_code", "2326", "numeric_cells", 1, "total", new BigDecimal("1000"))));
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC));
        var result = service.get("2326");
        assertEquals(0, result.carbonEmission().value().compareTo(result.gasEmissions().co2().co2eqValue()
                .add(result.gasEmissions().ch4().co2eqValue()).add(result.gasEmissions().n2o().co2eqValue())));
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new com.pyeongtaek.carbon.controller.BuildingCarbonIndicatorController(service)).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bems/v1/carbon-indicators").param("complexCode", "2326"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.co2.value").value(0.4567))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.co2.unit").value("tCO2"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.ch4.unit").value("kgCH4"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.ch4.co2eqValue").value(0.0000756))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.n2o.value").value(0.0085))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.gasEmissions.n2o.unit").value("kgN2O"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.components[0].gasEmissions.co2.value").value(0.4567))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.result.carbonEmission.value").value(0.4594106));
    }
    @Test void averageIncludesZeroButExcludesMissingAndDoesNotDependOnSelectedBuilding() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
            dbRow("complex_code", "A", "numeric_cells", 1, "total", new BigDecimal("1000")),
            dbRow("complex_code", "B", "numeric_cells", 1, "total", BigDecimal.ZERO),
            dbRow("complex_code", "C", "numeric_cells", 0, "total", BigDecimal.ZERO)));
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC));
        var a = service.get("A"); var c = service.get("C");
        // 00시 한 시간 × electric 한 종류 = 기대 1건이므로 선택 건물은 READY, 평균은 C 결측으로 PARTIAL
        assertEquals("READY", a.carbonEmission().status());
        assertEquals("PARTIAL", a.averageCarbonEmission().status());
        assertEquals(0, new BigDecimal("0.2297053").compareTo(a.averageCarbonEmission().value()));
        assertEquals(3, a.buildingCount()); assertEquals(2, a.includedBuildingCount());
        assertNull(c.carbonEmission().value());
        assertEquals(a.averageCarbonEmission(), c.averageCarbonEmission());
        assertEquals(0, a.averageCarbonEmission().value().compareTo(BuildingCarbonIndicatorService.total(a.averageGasEmissions())));
    }
    @Test void shareIsSelectedEmissionOverAllPyeongtaekEmissions() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
            dbRow("complex_code", "A", "numeric_cells", 6, "total", new BigDecimal("1000")),
            dbRow("complex_code", "B", "numeric_cells", 6, "total", new BigDecimal("3000")),
            dbRow("complex_code", "C", "numeric_cells", 6, "total", BigDecimal.ZERO),
            dbRow("complex_code", "D", "numeric_cells", 0, "total", BigDecimal.ZERO)));
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC));
        assertEquals(0, new BigDecimal("25").compareTo(service.get("A").carbonEmissionSharePercent().value()));
        assertEquals(0, new BigDecimal("75").compareTo(service.get("B").carbonEmissionSharePercent().value()));
        assertEquals(0, service.get("C").carbonEmissionSharePercent().value().signum());
        assertNull(service.get("D").carbonEmissionSharePercent().value());
        assertEquals("PARTIAL", service.get("A").carbonEmissionSharePercent().status());
        assertEquals(service.get("A").scopeCarbonEmission(), service.get("C").scopeCarbonEmission());
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
            dbRow("complex_code", "C", "numeric_cells", 6, "total", BigDecimal.ZERO)));
        assertNull(service.get("C").carbonEmissionSharePercent().value());
        assertEquals("ZERO_DENOMINATOR", service.get("C").carbonEmissionSharePercent().status());
    }
    @Test void tinyPositiveShareSurvivesApiForDisplayThreshold() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
            dbRow("complex_code", "A", "numeric_cells", 6, "total", BigDecimal.ONE),
            dbRow("complex_code", "B", "numeric_cells", 6, "total", new BigDecimal("9999999"))));
        var service = new BuildingCarbonIndicatorService(db, Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC));
        assertEquals(0, new BigDecimal("0.00001").compareTo(service.get("A").carbonEmissionSharePercent().value()));
    }
    /** 6종을 종류 구분 없이 합산하고 전기 배출계수 하나만 적용한다 (2026-09-16 사용자 결정). */
    @Test void allSixTypesAreSummedAndUseTheElectricityFactor() {
        assertEquals(List.of("electric", "heating", "elechot", "cold", "water", "gas"),
                BuildingCarbonIndicatorService.TYPES);

        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of(
            dbRow("complex_code", "A", "stat_type", "electric", "numeric_cells", 1, "total", new BigDecimal("1000")),
            dbRow("complex_code", "A", "stat_type", "gas", "numeric_cells", 1, "total", new BigDecimal("1000")),
            dbRow("complex_code", "B", "stat_type", "electric", "numeric_cells", 1, "total", new BigDecimal("1000")),
            dbRow("complex_code", "B", "stat_type", "gas", "numeric_cells", 0, "total", BigDecimal.ZERO)));
        var clock = Clock.fixed(Instant.parse("2026-09-09T15:05:00Z"), ZoneOffset.UTC);
        var service = new BuildingCarbonIndicatorService(db, clock);
        // 전기 1,000 kWh + 가스 1,000 kWh = 2,000 kWh × 0.0004594106
        var a = service.get("A");
        assertEquals(0, new BigDecimal("0.9188212").compareTo(a.carbonEmission().value()));
        assertEquals("READY", a.carbonEmission().status());
        assertEquals(2, a.components().size());
        // 한 종류가 미수신이면 나머지만 더하고 PARTIAL
        var b = service.get("B");
        assertEquals(0, new BigDecimal("0.4594106").compareTo(b.carbonEmission().value()));
        assertEquals("PARTIAL", b.carbonEmission().status());
    }
    @Test void rejectsOtherCities() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForList(anyString(), anyMap())).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> new BuildingCarbonIndicatorService(db).get("2001"));
    }
}
