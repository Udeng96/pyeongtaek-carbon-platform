package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CitizenParticipationServiceTest {
    @Test void yearBoundaryUsesKoreanTimeAndKeepsLargeRewardTotals() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForMap(anyString(), anyMap())).thenAnswer(call -> {
            Map<String, Object> params = call.getArgument(1);
            assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), params.get("start"));
            assertEquals(LocalDateTime.of(2027, 1, 1, 0, 5), params.get("now"));
            return Map.of("citizen_count", 2L, "total_rewards", new BigDecimal("3000000000"));
        });
        var service = new CitizenParticipationService(db,
                Clock.fixed(Instant.parse("2026-12-31T15:05:00Z"), ZoneOffset.UTC));
        var result = service.getStats();
        assertEquals(2027, result.year());
        assertEquals(2, result.citizenCount());
        assertEquals(new BigDecimal("3000000000"), result.totalRewards());
    }

    @Test void emptyDataIsZeroButDatabaseFailureIsNotZero() {
        var db = mock(NamedParameterJdbcTemplate.class);
        when(db.queryForMap(anyString(), anyMap()))
                .thenReturn(Map.of("citizen_count", 0L, "total_rewards", BigDecimal.ZERO))
                .thenThrow(new DataAccessResourceFailureException("unavailable"));
        var service = new CitizenParticipationService(db);
        assertEquals(BigDecimal.ZERO, service.getStats().totalRewards());
        assertThrows(DataAccessResourceFailureException.class, service::getStats);
    }
}
