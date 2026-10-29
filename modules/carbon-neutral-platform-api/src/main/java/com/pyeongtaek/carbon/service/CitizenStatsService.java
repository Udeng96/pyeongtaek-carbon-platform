package com.pyeongtaek.carbon.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * 통계 · 시민 참여 탭. reward.reward_activity 한 테이블에서 뽑는다.
 *
 * <p>사업 구분은 lnk_tgt(G1/G3/G4), 참여 시민은 did_id 중복 제거, 포인트는 적립이 확정된
 * g5_yn='Y' 의 amt 만 더한다. 홈 카드(CitizenParticipationService)와 같은 기준이라
 * 같은 기간을 조회하면 같은 값이 나온다.
 */
@Service
@RequiredArgsConstructor
public class CitizenStatsService {

    private static final List<String> KEYS = List.of("G1", "G3", "G4");
    private static final Map<String, String> NAMES = Map.of(
            "G1", "G1 그린 빌딩", "G3", "G3 그린 포레스트", "G4", "G4 그린 리유즈");
    private static final Map<String, String> COLORS = Map.of(
            "G1", "#6FA8DC", "G3", "#F1C75B", "G4", "#E07A5F");

    /** 홈 카드와 같은 제외 조건 — 재시도 로그가 아니라 활동을 센다. */
    private static final String WHERE = """
            WHERE NOT (rew_id = 'TESTG5001' AND act_id = '01')
              AND (CAST(:start AS timestamp) IS NULL OR reg_dt >= CAST(:start AS timestamp))
              AND (CAST(:end AS timestamp) IS NULL OR reg_dt < CAST(:end AS timestamp))
              AND lnk_tgt IN (:projects)
            """;

    /** 사업별 + 전체 합계를 한 번에 — project 가 null 인 행이 전체 합계다. */
    private static final String TOTALS_SQL = """
            SELECT lnk_tgt AS project,
                   count(*) AS activities,
                   count(DISTINCT NULLIF(btrim(did_id), '')) AS citizens,
                   COALESCE(sum(amt) FILTER (WHERE g5_yn = 'Y'), 0) AS points
            FROM reward.reward_activity
            """ + WHERE + """
            GROUP BY GROUPING SETS ((lnk_tgt), ())
            """;

    /** 시민 참여 상세 — 월별 행, 일별 칸 */
    private static final String DAILY_SQL = """
            SELECT lnk_tgt AS project,
                   to_char(reg_dt, 'YYYY-MM') AS bucket,
                   EXTRACT(day FROM reg_dt)::int AS slot,
                   count(DISTINCT NULLIF(btrim(did_id), '')) AS value
            FROM reward.reward_activity
            """ + WHERE + """
            GROUP BY 1, 2, 3
            """;

    /** 포인트 상세 — 연도별 행, 월별 칸 */
    private static final String MONTHLY_SQL = """
            SELECT lnk_tgt AS project,
                   to_char(reg_dt, 'YYYY') AS bucket,
                   EXTRACT(month FROM reg_dt)::int AS slot,
                   COALESCE(sum(amt) FILTER (WHERE g5_yn = 'Y'), 0) AS value
            FROM reward.reward_activity
            """ + WHERE + """
            GROUP BY 1, 2, 3
            """;

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> stats(LocalDate from, LocalDate to, Set<String> projects) {
        var selected = projects.stream().map(String::toUpperCase).toList();
        var params = new MapSqlParameterSource()
                .addValue("start", from == null ? null : from.atStartOfDay())
                .addValue("end", to == null ? null : to.plusDays(1).atStartOfDay())
                .addValue("projects", selected.isEmpty() ? KEYS : selected);

        long activities = 0, citizens = 0, points = 0;
        var byProject = new LinkedHashMap<String, long[]>();   // project -> [activities, citizens, points]
        for (var row : jdbc.queryForList(TOTALS_SQL, params)) {
            String project = (String) row.get("project");
            long[] values = {num(row.get("activities")), num(row.get("citizens")), num(row.get("points"))};
            if (project == null) { activities = values[0]; citizens = values[1]; points = values[2]; }
            else byProject.put(project, values);
        }

        var daily = buckets(DAILY_SQL, params, 31);
        var monthly = buckets(MONTHLY_SQL, params, 12);

        var citizenProjects = new ArrayList<Map<String, Object>>();
        var rewardProjects = new ArrayList<Map<String, Object>>();
        var citizenSeries = new ArrayList<Map<String, Object>>();
        var rewardSeries = new ArrayList<Map<String, Object>>();
        var citizenTable = new ArrayList<Map<String, String>>();
        var rewardTable = new ArrayList<Map<String, String>>();
        for (String key : KEYS) {
            long[] values = byProject.get(key);
            if (values == null) continue;
            String name = NAMES.get(key), color = COLORS.get(key);
            citizenProjects.add(project(name, values[1], citizens, color, "명"));
            rewardProjects.add(project(name, values[2], points, color, "P"));

            // 차트는 12칸 고정이라 연도가 여럿이면 같은 달끼리 합산된다.
            long[] citizenMonths = new long[12], rewardMonths = new long[12];
            for (var entry : daily.getOrDefault(key, Map.of()).entrySet()) {
                int month = Integer.parseInt(entry.getKey().substring(5));
                for (int day = 1; day <= 31; day++) citizenMonths[month - 1] += entry.getValue()[day - 1];
                citizenTable.add(row(name, entry.getKey(), "d", entry.getValue(), 31));
            }
            for (var entry : monthly.getOrDefault(key, Map.of()).entrySet()) {
                for (int month = 1; month <= 12; month++) rewardMonths[month - 1] += entry.getValue()[month - 1];
                rewardTable.add(row(name, entry.getKey(), "m", entry.getValue(), 12));
            }
            citizenSeries.add(Map.of("name", name, "data", citizenMonths));
            rewardSeries.add(Map.of("name", name, "data", rewardMonths));
        }

        var result = new LinkedHashMap<String, Object>();
        result.put("summary", Map.of("citizenCount", citizens, "totalRewards", points));
        result.put("citizenStats", Map.of("activityCount", number(activities), "participantCount", number(citizens)));
        result.put("rewardStats", Map.of("totalPoints", number(points)));
        result.put("citizenProjects", citizenProjects);
        result.put("rewardProjects", rewardProjects);
        result.put("citizenSeries", citizenSeries);
        result.put("rewardSeries", rewardSeries);
        result.put("citizenTableRows", citizenTable);
        result.put("rewardTableRows", rewardTable);
        return result;
    }

    /** project -> bucket -> slot 별 값 배열 */
    private Map<String, Map<String, long[]>> buckets(String sql, MapSqlParameterSource params, int slots) {
        var result = new LinkedHashMap<String, Map<String, long[]>>();
        for (var row : jdbc.queryForList(sql, params)) {
            result.computeIfAbsent((String) row.get("project"), k -> new TreeMap<>())
                    .computeIfAbsent((String) row.get("bucket"), k -> new long[slots])
                    [((Number) row.get("slot")).intValue() - 1] = num(row.get("value"));
        }
        return result;
    }

    private Map<String, String> row(String name, String bucket, String prefix, long[] values, int slots) {
        var row = new LinkedHashMap<String, String>();
        row.put("project", name);
        row.put("date", bucket);
        for (int i = 1; i <= slots; i++) row.put(prefix + i, number(values[i - 1]));
        return row;
    }

    private Map<String, Object> project(String name, long value, long total, String color, String unit) {
        return Map.of("name", name, "value", value, "pct", total == 0 ? 0.0 : value * 100.0 / total,
                "label", number(value), "color", color, "unit", unit);
    }

    private static long num(Object value) { return value == null ? 0L : ((Number) value).longValue(); }

    private static String number(long value) { return String.format(Locale.US, "%,d", value); }
}
