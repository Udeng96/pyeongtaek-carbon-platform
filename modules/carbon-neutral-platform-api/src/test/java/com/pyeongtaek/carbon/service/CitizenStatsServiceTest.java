package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CitizenStatsServiceTest {

    private static Map<String, Object> row(Object... pairs) {
        var map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    @SuppressWarnings("unchecked")
    @Test void splitsTotalsByProjectAndFillsDetailTables() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        when(jdbc.queryForList(anyString(), any(MapSqlParameterSource.class))).thenAnswer(call -> {
            String sql = call.getArgument(0);
            if (sql.contains("GROUPING SETS")) return List.of(
                    row("project", "G1", "activities", 4L, "citizens", 3L, "points", 700L),
                    row("project", "G4", "activities", 2L, "citizens", 2L, "points", 300L),
                    row("project", null, "activities", 6L, "citizens", 4L, "points", 1000L));
            if (sql.contains("'YYYY-MM'")) return List.of(
                    row("project", "G1", "bucket", "2026-09", "slot", 3, "value", 3L),
                    row("project", "G4", "bucket", "2026-08", "slot", 28, "value", 2L));
            return List.of(
                    row("project", "G1", "bucket", "2026", "slot", 9, "value", 700L),
                    row("project", "G4", "bucket", "2026", "slot", 8, "value", 300L));
        });

        var result = new CitizenStatsService(jdbc).stats(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 9, 28), Set.of());

        // 참여 시민 수는 사업별 합(3+2)이 아니라 중복 제거된 전체(4)다.
        assertThat((Map<String, Object>) result.get("summary"))
                .containsEntry("citizenCount", 4L).containsEntry("totalRewards", 1000L);
        assertThat((Map<String, Object>) result.get("citizenStats"))
                .containsEntry("activityCount", "6").containsEntry("participantCount", "4");

        var projects = (List<Map<String, Object>>) result.get("rewardProjects");
        assertThat(projects).extracting(p -> p.get("name")).containsExactly("G1 그린 빌딩", "G4 그린 리유즈");
        assertThat(projects).extracting(p -> p.get("pct")).containsExactly(70.0, 30.0);

        var rewardRows = (List<Map<String, String>>) result.get("rewardTableRows");
        long tablePoints = rewardRows.stream().flatMap(r -> r.entrySet().stream())
                .filter(e -> e.getKey().matches("m\\d+"))
                .mapToLong(e -> Long.parseLong(e.getValue().replace(",", ""))).sum();
        assertThat(tablePoints).isEqualTo(1000L);
        assertThat(rewardRows.get(0)).containsEntry("date", "2026").containsEntry("m9", "700");

        var citizenRows = (List<Map<String, String>>) result.get("citizenTableRows");
        assertThat(citizenRows.get(0)).containsEntry("date", "2026-09").containsEntry("d3", "3");

        var rewardSeries = (List<Map<String, Object>>) result.get("rewardSeries");
        assertThat((long[]) rewardSeries.get(0).get("data")).containsExactly(0, 0, 0, 0, 0, 0, 0, 0, 700, 0, 0, 0);
    }
}
