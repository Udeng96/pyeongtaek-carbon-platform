package com.pyeongtaek.carbon.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeviceHealthServiceTest {

    @Test void historicalAndFutureRangesNeverReturnCurrentDevices() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        var service = service(jdbc);
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        for (var date : List.of(today.minusDays(1), today.plusDays(1))) {
            var result = service.monitoring(date, date);
            assertThat((List<?>) result.get("resourceList")).isEmpty();
            assertThat(((Map<?, ?>) result.get("summary")).get("total")).isEqualTo(0);
        }
        verifyNoInteractions(jdbc);
    }

    @Test void todayInclusiveRangesAndUnspecifiedRangesUseCurrentSnapshot() {
        var service = spy(service(mock(NamedParameterJdbcTemplate.class)));
        var snapshot = Map.<String, Object>of("current", true);
        doReturn(snapshot).when(service).monitoring();
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        assertThat(service.monitoring(today, today)).isSameAs(snapshot);
        assertThat(service.monitoring(today.minusDays(89), today)).isSameAs(snapshot);
        assertThat(service.monitoring(null, null)).isSameAs(snapshot);
    }

    private static Map<String, Object> row(String id, String name, LocalDateTime receivedAt, Object... extra) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", id);
        map.put("name", name);
        map.put("location", "경기 평택시");
        map.put("lat", 37.0);
        map.put("lng", 127.0);
        map.put("received_at", receivedAt == null ? null : Timestamp.valueOf(receivedAt));
        for (int i = 0; i < extra.length; i += 2) map.put((String) extra[i], extra[i + 1]);
        return map;
    }

    private static DeviceHealthService service(NamedParameterJdbcTemplate jdbc) {
        var service = new DeviceHealthService(jdbc, mock(G3DataService.class));
        ReflectionTestUtils.setField(service, "inactiveThresholdHours", 24L);
        ReflectionTestUtils.setField(service, "petInactiveThresholdHours", 48L);
        ReflectionTestUtils.setField(service, "solarFromHour", 8);
        ReflectionTestUtils.setField(service, "solarToHour", 17);
        return service;
    }

    /** 저장이 안 됐으면 미수신, 저장은 됐는데 값이 이상하면 오류 (2026-09-28 기준) */
    @Test void separatesMissingDataFromBadValues() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        var fresh = LocalDateTime.now().minusHours(1);
        var stale = LocalDateTime.now().minusDays(30);
        when(jdbc.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            String sql = call.getArgument(0);
            if (sql.contains("bems_stat_hourly")) return List.of(
                    row("2324", "건물-정상", fresh, "bad", false),
                    row("2312", "건물-저장없음", null, "bad", false),
                    row("2305", "건물-음수", fresh, "bad", true));
            if (sql.contains("krems_plant")) return List.of(
                    row("483", "태양광-정상", fresh, "missing", false, "bad", false),
                    row("484", "태양광-수신기록없음", null, "missing", false, "bad", false),
                    row("485", "태양광-0과null", fresh, "missing", false, "bad", true),
                    row("486", "태양광-그시각행없음", fresh, "missing", true, "bad", true),
                    row("487", "태양광-오래됨", stale, "missing", false, "bad", true));
            return List.of(row("A", "수거기-정상", fresh, "is_error", false),
                    row("B", "수거기-오래됨", stale, "is_error", false),
                    row("C", "수거기-오류보고", fresh, "is_error", true));
        });
        when(jdbc.queryForList(anyString(), anyMap(), eq(Boolean.class))).thenReturn(List.of(false));

        var devices = service(jdbc).devices();

        assertThat(devices).extracting(DeviceHealthService.Device::id,
                        DeviceHealthService.Device::type, DeviceHealthService.Device::status)
                .containsExactly(
                        tuple("2324", "building", "normal"),
                        tuple("2312", "building", "no-receive"),   // 저장된 값 없음
                        tuple("2305", "building", "error"),        // 음수 사용량
                        tuple("483", "solar", "normal"),
                        tuple("484", "solar", "no-receive"),       // 수신 기록이 없음
                        tuple("485", "solar", "error"),            // 발전량 0 + 전압 null
                        tuple("486", "solar", "no-receive"),       // 그 시각 행이 아직 없음
                        tuple("487", "solar", "no-receive"),       // 값이 이상해도 오래되면 미수신이 먼저
                        tuple("A", "pet", "normal"),
                        tuple("B", "pet", "no-receive"),
                        tuple("C", "pet", "error"));
        assertThat(devices.get(2).reason()).isEqualTo("그린 빌딩이 오류상태를 보고했습니다.");
        assertThat(devices.get(5).reason()).isEqualTo("태양광이 오류상태를 보고했습니다.");
        assertThat(devices.get(10).reason()).isEqualTo("수거기가 오류 상태를 보고했습니다.");
    }

    /**
     * 호출이 한 번 실패했어도 값이 저장돼 있으면 정상이다. 실패 여부는 미수신 사유 문구에만 쓴다
     * (PET 상태 수집이 429 로 실패한 뒤 곧바로 성공해도 40대가 전부 미수신으로 잡히던 문제).
     */
    @Test void failedCallDoesNotOverrideStoredValues() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        var fresh = LocalDateTime.now().minusHours(1);
        when(jdbc.queryForList(anyString(), anyMap())).thenAnswer(call -> {
            String sql = call.getArgument(0);
            if (sql.contains("bems_stat_hourly")) return List.of(row("2324", "건물", fresh, "bad", false));
            if (sql.contains("krems_plant"))
                return List.of(row("483", "태양광", fresh, "missing", false, "bad", false));
            return List.of(row("A", "수거기-값있음", fresh, "is_error", false),
                    row("B", "수거기-값없음", null, "is_error", false));
        });
        // 모든 잡의 마지막 호출이 실패한 상태
        when(jdbc.queryForList(anyString(), anyMap(), eq(Boolean.class))).thenReturn(List.of(true));

        var devices = service(jdbc).devices();

        assertThat(devices).extracting(DeviceHealthService.Device::name,
                        DeviceHealthService.Device::status)
                .containsExactly(tuple("건물", "normal"),
                        tuple("태양광", "normal"),
                        tuple("수거기-값있음", "normal"),
                        tuple("수거기-값없음", "no-receive"));
        // 값이 없는 장비만, 그 이유를 호출 실패로 설명한다
        assertThat(devices.get(3).reason()).isEqualTo("수집 API 응답을 받지 못해 저장된 값이 없습니다.");
    }

    @Test void summaryCountsMatchTheDeviceList() {
        var jdbc = mock(NamedParameterJdbcTemplate.class);
        when(jdbc.queryForList(anyString(), anyMap())).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), anyMap(), eq(Boolean.class))).thenReturn(false);
        var service = service(jdbc);

        var devices = List.of(
                new DeviceHealthService.Device("building", "1", "가", "", null, "normal", "", 0.0, 0.0),
                new DeviceHealthService.Device("solar", "2", "나", "", null, "no-receive", "", 0.0, 0.0),
                new DeviceHealthService.Device("pet", "3", "다", "", null, "error", "", 0.0, 0.0),
                new DeviceHealthService.Device("pet", "4", "라", "", null, "normal", "", 0.0, 0.0));

        assertThat(service.summary(devices))
                .containsEntry("total", 4).containsEntry("normal", 2L)
                .containsEntry("error", 1L).containsEntry("inactive", 1L)
                .containsEntry("normalBadge", "50.0%");
    }

    @Test void solarIsJudgedAtTheLastCollectedDaytimeHour() {
        var service = service(mock(NamedParameterJdbcTemplate.class));
        // 현재 시각은 아직 수집 전이라 한 시간 전을 본다
        assertThat(service.lastCollectedDaytimeHour(LocalDateTime.of(2026, 9, 28, 14, 28)))
                .isEqualTo(LocalDateTime.of(2026, 9, 28, 13, 0));
        // 낮이 막 시작한 직후면 전날 마지막 낮 시각으로 내려간다
        assertThat(service.lastCollectedDaytimeHour(LocalDateTime.of(2026, 9, 28, 8, 30)))
                .isEqualTo(LocalDateTime.of(2026, 9, 27, 17, 0));
        // 해가 진 뒤에는 그날 마지막 낮 시각
        assertThat(service.lastCollectedDaytimeHour(LocalDateTime.of(2026, 9, 28, 22, 0)))
                .isEqualTo(LocalDateTime.of(2026, 9, 28, 17, 0));
    }
}
