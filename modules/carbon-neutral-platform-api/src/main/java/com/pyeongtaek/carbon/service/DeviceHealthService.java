package com.pyeongtaek.carbon.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 장비 한 대씩의 수신 상태. 데이터 건강도 카드와 데이터 모니터링 화면이 같은 목록을 쓴다.
 *
 * <p>판정 기준 (2026-09-28 사용자 결정)
 * <pre>
 *   미수신 : 값이 DB 에 저장되지 않은 경우. 수집 호출이 최종 실패(400·타임아웃 등)했거나,
 *            판정 시점에 그 장비의 값이 남아 있지 않다.
 *   오류   : 저장은 됐는데 값이 이상한 경우. 건물 사용량·태양광 전압의 음수,
 *            낮인데 발전량 0 이면서 인버터 전압도 없는 조합, PET 의 is_error.
 *   정상   : 나머지.
 * </pre>
 *
 * <p>"값이 크다"는 오류로 보지 않는다. 상한을 정할 근거가 없어서다
 * (해창중·성동초 가스가 누적 계량값처럼 들어오는 건 G1 업체 문의 중).
 *
 * <p>대상은 평택 BEMS 건물 · 평택 태양광(PV) · PET 수거기·설정된 운영 G3 IoT.
 * G1/G4는 현재 상태, G3는 저장된 원천 수신 이력으로 과거 조회도 지원한다.
 */
@Service
@RequiredArgsConstructor
public class DeviceHealthService {

    public record Device(String type, String id, String name, String location,
                         LocalDateTime receivedAt, String status, String reason,
                         Double lat, Double lng) {}

    /** 히트맵 열 순서 — 화면의 COLUMN_TYPE_MAP 과 같은 순서여야 한다. */
    public static final List<String> TYPES = List.of("building", "solar", "pet", "iot");
    public static final List<String> COLUMNS = List.of("그린 빌딩", "태양광", "PET 수거기", "IoT");

    private static final String NORMAL = "normal", ERROR = "error", INACTIVE = "no-receive";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

    @Value("${dashboard.data-health.inactive-threshold-hours}")
    private long inactiveThresholdHours;
    /** PET 수거기는 수집 주기가 길어 기준이 따로다 */
    @Value("${dashboard.data-health.pet-inactive-threshold-hours}")
    private long petInactiveThresholdHours;
    @Value("${dashboard.data-health.solar-daytime-from-hour}")
    private int solarFromHour;
    @Value("${dashboard.data-health.solar-daytime-to-hour}")
    private int solarToHour;

    private final NamedParameterJdbcTemplate jdbc;
    private final G3DataService g3;

    /**
     * 평택 건물별 마지막 수신 시각.
     *
     * <p>측정 시각이 아니라 저장 시각(synced_at)을 쓴다. BEMS API 가 하루치 24칸을 0 으로
     * 미리 채워 보내서, 값이 있는 마지막 칸을 고르면 언제나 23시(미래 시각)가 나오기 때문이다.
     * 값이 하나도 없는 행(평택 40개의 electric 은 원본이 전부 NULL)은 수신으로 보지 않는다.
     */
    private static final String BEMS_SQL = """
        SELECT c.complex_code AS id, c.name, c.addr AS location, c.lat, c.lon AS lng,
               (SELECT max(h.synced_at) FROM g1.bems_stat_hourly h
                WHERE h.complex_code = c.complex_code AND h.val_date >= :sinceYmd
                  AND num_nonnulls(h.val_0, h.val_1, h.val_2, h.val_3, h.val_4, h.val_5, h.val_6, h.val_7, h.val_8, h.val_9, h.val_10, h.val_11, h.val_12, h.val_13, h.val_14, h.val_15, h.val_16, h.val_17, h.val_18, h.val_19, h.val_20, h.val_21, h.val_22, h.val_23) > 0) AS received_at,
               EXISTS (SELECT 1 FROM g1.bems_stat_hourly h
                WHERE h.complex_code = c.complex_code AND h.val_date >= :sinceYmd
                  AND least(h.val_0, h.val_1, h.val_2, h.val_3, h.val_4, h.val_5, h.val_6, h.val_7, h.val_8, h.val_9, h.val_10, h.val_11, h.val_12, h.val_13, h.val_14, h.val_15, h.val_16, h.val_17, h.val_18, h.val_19, h.val_20, h.val_21, h.val_22, h.val_23) < 0) AS bad
        FROM g1.bems_complex c
        WHERE c.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
        ORDER BY c.name
        """;

    /**
     * 평택 PV 의 판정 시각 기준 상태.
     *
     * <p>bad = 저장은 됐는데 값이 이상함. 발전량 0 과 인버터 전압 null 이 함께 온 행은
     * 측정이 되지 않은 값으로 보고 오류로 센다.
     *
     * <p>received_at 은 최근에 실제 값이 들어온 마지막 시각이다. 미수신 판정도 이 값으로
     * 하므로(건물·PET 와 같은 방식), 값이 한 번도 안 들어온 장비는 오류가 아니라 미수신이다.
     */
    // 원천 발전량의 음수 부호는 유지하며 오류로 판정하지 않는다 (2026-09-28 사용자 확인).
    private static final String KREMS_SQL = """
        SELECT p.plant_seq::text AS id, p.plant_nm AS name,
               coalesce(p.addr, '') AS location, p.latitude AS lat, p.longitude AS lng,
               (k.plant_seq IS NULL) AS missing,
               (k.pv_volt < 0
                OR (coalesce(k.pow_gen, 0) = 0 AND k.pv_volt IS NULL)) AS bad,
               (SELECT max(v.sum_dt) FROM g1.krems_stat_hourly v
                WHERE v.plant_seq = p.plant_seq AND v.sum_dt >= :since
                  AND (v.pow_gen <> 0 OR v.pv_volt IS NOT NULL)) AS received_at
        FROM g1.krems_plant p
        LEFT JOIN g1.krems_stat_hourly k ON k.plant_seq = p.plant_seq AND k.sum_dt = :at
        WHERE upper(p.energy_src) = 'PV'
          AND p.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
        ORDER BY p.plant_nm
        """;

    /** PET 수거기 — 상태표가 현재 스냅샷 한 행씩이라 그대로 읽는다 */
    private static final String PET_SQL = """
        SELECT m.machine_code AS id, m.name, coalesce(m.location, '') AS location,
               m.latitude AS lat, m.longitude AS lng,
               s.last_status_at AS received_at, coalesce(s.is_error, false) AS is_error
        FROM g4.petlang_machine m
        LEFT JOIN g4.petlang_machine_status s ON s.machine_code = m.machine_code
        ORDER BY m.name
        """;

    /**
     * 가장 최근에 끝난 수집 호출이 실패했는지. 상태는 DB 에 값이 있느냐로만 정하고,
     * 이 값은 미수신 사유 문구를 고르는 데만 쓴다. 뒤이어 성공한 호출이 있으면 값은 저장돼 있다.
     */
    private static final String FAILED_SQL = """
        SELECT success_yn = 'N' AS failed
        FROM public.api_collection_call_log
        WHERE job_code = :job AND call_status = 'FINISHED'
        ORDER BY started_at DESC LIMIT 1
        """;

    @Transactional(readOnly = true)
    public List<Device> devices() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        LocalDateTime deadline = now.minusHours(inactiveThresholdHours);
        var devices = new ArrayList<Device>();

        // 상태는 저장된 값으로만 정한다. 호출 실패 여부는 미수신 사유를 설명할 때만 쓴다.
        boolean bemsFailed = lastCallFailed("BEMS_HO");
        String sinceYmd = deadline.toLocalDate().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        for (var row : jdbc.queryForList(BEMS_SQL, Map.of("sinceYmd", sinceYmd))) {
            var received = timestamp(row.get("received_at"));
            boolean missing = received == null || received.isBefore(deadline);
            devices.add(device("building", row, received,
                    missing ? INACTIVE : flag(row, "bad") ? ERROR : NORMAL,
                    bemsFailed ? "수집 API 응답을 받지 못해 저장된 값이 없습니다."
                            : inactiveThresholdHours + "시간 이상 데이터가 수신되지 않았습니다.",
                    "그린 빌딩이 오류상태를 보고했습니다."));
        }

        // 태양광은 밤에 발전 0 이 정상이라 낮 시각만 본다. 직전 시각까지만 — 현재 시각은 아직 수집 전이다.
        boolean kremsFailed = lastCallFailed("KREMS_HO");
        LocalDateTime at = lastCollectedDaytimeHour(now);
        var solarParams = Map.of("at", at, "since", at.minusDays(7));
        for (var row : jdbc.queryForList(KREMS_SQL, solarParams)) {
            var received = timestamp(row.get("received_at"));
            // 판정 시각의 행이 없으면(=아직 안 들어왔으면) 오류가 아니라 미수신이다.
            // 이 조건을 빼면 제공처가 그 시각을 아직 안 올렸을 때 전부 오류로 잡힌다.
            // 수신 기록이 아예 없거나 오래된 것도 미수신으로 본다 (건물·PET 와 같은 기준).
            boolean missing = flag(row, "missing") || received == null || received.isBefore(deadline);
            devices.add(device("solar", row, received,
                    missing ? INACTIVE : flag(row, "bad") ? ERROR : NORMAL,
                    kremsFailed ? "수집 API 응답을 받지 못해 저장된 값이 없습니다."
                            : inactiveThresholdHours + "시간 이상 데이터가 수신되지 않았습니다.",
                    "태양광이 오류상태를 보고했습니다."));
        }

        boolean petFailed = lastCallFailed("PET_STATUS");
        LocalDateTime petDeadline = now.minusHours(petInactiveThresholdHours);
        for (var row : jdbc.queryForList(PET_SQL, Map.of())) {
            // is_operational 은 쓰지 않는다. 40대 모두 true 인데 그중 상당수가 몇 달째 보고가 없다.
            var received = timestamp(row.get("received_at"));
            boolean missing = received == null || received.isBefore(petDeadline);
            devices.add(device("pet", row, received,
                    missing ? INACTIVE : flag(row, "is_error") ? ERROR : NORMAL,
                    petFailed ? "수집 API 응답을 받지 못해 저장된 값이 없습니다."
                            : petInactiveThresholdHours + "시간 이상 데이터가 수신되지 않았습니다.",
                    "수거기가 오류 상태를 보고했습니다."));
        }
        devices.addAll(g3.health(null,null,now));
        return devices;
    }

    private Device device(String type, Map<String, Object> row, LocalDateTime receivedAt,
                          String status, String inactiveReason, String errorReason) {
        String reason = switch (status) {
            case INACTIVE -> inactiveReason;
            case ERROR -> errorReason;
            default -> "데이터 통신 정상";
        };
        return new Device(type, String.valueOf(row.get("id")), (String) row.get("name"),
                (String) row.get("location"), receivedAt, status, reason,
                number(row.get("lat")), number(row.get("lng")));
    }

    private static boolean flag(Map<String, Object> row, String key) {
        return Boolean.TRUE.equals(row.get(key));
    }

    private static LocalDateTime timestamp(Object value) {
        return value == null ? null : ((Timestamp) value).toLocalDateTime();
    }

    /** 홈 카드용 요약 — 목록과 같은 판정이라 두 화면이 어긋나지 않는다. */
    public Map<String, Object> summary(List<Device> devices) {
        long normal = count(devices, NORMAL);
        var result = new LinkedHashMap<String, Object>();
        result.put("total", devices.size());
        result.put("normal", normal);
        result.put("normalBadge", devices.isEmpty() ? null
                : String.format("%.1f%%", normal * 100.0 / devices.size()));
        result.put("error", count(devices, ERROR));
        result.put("inactive", count(devices, INACTIVE));
        return result;
    }

    /** 오늘을 포함하지 않으면 저장된 G3 원천 이력으로만 조회한다. G1/G4 과거 상태는 재구성하지 않는다. */
    public Map<String, Object> monitoring(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        if (from != null && to != null && (today.isBefore(from) || today.isAfter(to))) {
            return monitoring(g3.health(from,to,to.plusDays(1).atStartOfDay().minusNanos(1)));
        }
        return monitoring();
    }

    /** 모니터링 화면 응답 — 요약 + 히트맵 + 장비 목록 */
    public Map<String, Object> monitoring() {
        return monitoring(devices());
    }

    private Map<String, Object> monitoring(List<Device> devices) {
        var rows = new ArrayList<Map<String, Object>>();
        String[][] statuses = {{NORMAL, "정상"}, {ERROR, "오류"}, {INACTIVE, "미수신"}};
        for (int i = 0; i < statuses.length; i++) {
            String status = statuses[i][0];
            var values = TYPES.stream()
                    .map(type -> devices.stream()
                            .filter(d -> d.type().equals(type) && d.status().equals(status)).count())
                    .toList();
            rows.add(Map.of("label", statuses[i][1], "type", status, "yIndex", 2 - i, "values", values));
        }
        return Map.of("summary", summary(devices),
                "heatmap", Map.of("columns", COLUMNS, "rows", rows),
                "resourceList", devices.stream().map(DeviceHealthService::item).toList());
    }

    private static Map<String, Object> item(Device d) {
        var map = new LinkedHashMap<String, Object>();
        map.put("id", d.type() + "-" + d.id());
        map.put("type", d.type());
        map.put("name", d.name());
        map.put("location", d.location());
        map.put("receivedAt", d.receivedAt() == null ? null : d.receivedAt().toString());
        map.put("time", d.receivedAt() == null ? "-" : d.receivedAt().format(TIME));
        map.put("desc", d.reason());
        map.put("status", d.status());
        map.put("lat", d.lat());
        map.put("lng", d.lng());
        return map;
    }

    /**
     * 수집이 끝났을 마지막 낮 시각. 현재 시각은 아직 수집 전이라(제공처가 한 시간쯤 늦게 올린다)
     * 한 시간 전을 본다. 그 시각이 낮보다 이르면 전날 마지막 낮 시각으로 내려간다.
     */
    LocalDateTime lastCollectedDaytimeHour(LocalDateTime now) {
        LocalDateTime target = now.minusHours(1);
        if (target.getHour() < solarFromHour) return target.toLocalDate().minusDays(1).atTime(solarToHour, 0);
        return target.toLocalDate().atTime(Math.min(target.getHour(), solarToHour), 0);
    }

    private boolean lastCallFailed(String jobCode) {
        var failed = jdbc.queryForList(FAILED_SQL, Map.of("job", jobCode), Boolean.class);
        return !failed.isEmpty() && Boolean.TRUE.equals(failed.get(0));
    }

    private static long count(List<Device> devices, String status) {
        return devices.stream().filter(d -> d.status().equals(status)).count();
    }

    private static Double number(Object value) {
        return value == null ? null : ((Number) value).doubleValue();
    }
}
