package com.pyeongtaek.carbon.service;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Stored BEMS readings only: this endpoint never calls or synchronizes the provider. */
@Service
public class BuildingEnergyIndicatorService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public BuildingEnergyIndicatorService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.system(ZoneId.of("Asia/Seoul")));
    }

    BuildingEnergyIndicatorService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record Indicator(BigDecimal value, String status) {}
    public record Result(String complexCode, String date, int throughHour, String timezone,
                         List<String> scopeCodes, int buildingCount, int completeBuildingCount,
                         Indicator consumption, Indicator previousConsumption,
                         Indicator changePercent, Indicator scopeConsumption,
                         Indicator consumptionSharePercent, Indicator scopeAverageConsumption,
                         String unit, String unitStatus) {}

    // Address tokens prevent matching unrelated roads such as "평택시로".
    static final String SQL = """
        WITH scope AS (
          SELECT complex_code FROM g1.bems_complex
          WHERE addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
        ), days AS (
          SELECT :today AS val_date UNION ALL SELECT :yesterday
        )
        SELECT c.complex_code, d.val_date,
          count(v.value) FILTER (WHERE jsonb_typeof(v.value) = 'number') AS numeric_cells,
          sum(CASE WHEN jsonb_typeof(v.value) = 'number'
                   THEN v.value::text::numeric END) AS total
        FROM scope c CROSS JOIN days d
        LEFT JOIN g1.bems_stat_hourly h ON h.complex_code = c.complex_code
          AND h.val_date = d.val_date
          -- 6종 합산 (2026-09-15 사용자 결정). 원래 화면 라벨이 6종 모두 kWh 이고, 2026-09-22 사용자 확인: 태양광 외 G1은 kWh
          AND h.stat_type IN ('electric','heating','elechot','cold','water','gas')
        LEFT JOIN LATERAL jsonb_each(to_jsonb(h)) v
          ON v.key IN (:hours)
        GROUP BY c.complex_code, d.val_date ORDER BY c.complex_code, d.val_date
        """;

    @Transactional(readOnly = true)
    public Result get(String code, List<String> requestedCodes) {
        if (code == null || code.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "complexCode is required");
        // Legacy complexCodes is ignored: the denominator is always all Pyeongtaek buildings.
        var now = ZonedDateTime.now(clock).withZoneSameInstant(ZoneId.of("Asia/Seoul"));
        String today = now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE);
        String yesterday = now.toLocalDate().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        var hours = new ArrayList<String>();
        for (int i = 0; i <= now.getHour(); i++) hours.add("val_" + i);
        var params = new HashMap<String, Object>();
        params.put("today", today); params.put("yesterday", yesterday);
        params.put("hours", hours);
        var rows = jdbc.queryForList(SQL, params);
        var current = new TreeMap<String, BigDecimal>();
        var previous = new TreeMap<String, BigDecimal>();
        var currentComplete = new HashSet<String>();
        var previousComplete = new HashSet<String>();
        int expected = hours.size() * 6;
        for (var row : rows) {
            String rowCode = (String) row.get("complex_code");
            int cells = ((Number) row.get("numeric_cells")).intValue();
            BigDecimal total = cells > 0 ? (BigDecimal) row.get("total") : null;
            if (cells == expected) {
                (today.equals(row.get("val_date")) ? currentComplete : previousComplete).add(rowCode);
            }
            (today.equals(row.get("val_date")) ? current : previous).put(rowCode, total);
        }
        if (!current.containsKey(code)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Selected building is not in Pyeongtaek");
        BigDecimal selected = current.get(code), prior = previous.get(code);
        int complete = currentComplete.size();
        var known = current.values().stream().filter(Objects::nonNull).toList();
        BigDecimal scopeTotal = known.stream().reduce(BigDecimal::add).orElse(null);
        // 평택 전체 건물 평균. 미수신 건물은 분모에서 제외한다.
        BigDecimal scopeAverage = scopeTotal == null ? null
                : scopeTotal.divide(BigDecimal.valueOf(known.size()), 3, RoundingMode.HALF_UP);
        boolean selectedFull = currentComplete.contains(code);
        boolean priorFull = previousComplete.contains(code);
        boolean scopeFull = complete == current.size();
        return new Result(code, today, now.getHour(), "Asia/Seoul", List.copyOf(current.keySet()),
                current.size(), complete, withCompleteness(reading(toKwh(selected)), selectedFull),
                withCompleteness(reading(toKwh(prior)), priorFull),
                withCompleteness(change(selected, prior), selectedFull && priorFull),
                withCompleteness(reading(toKwh(scopeTotal)), scopeFull),
                withCompleteness(share(selected, scopeTotal), selectedFull && scopeFull),
                withCompleteness(reading(toKwh(scopeAverage)), scopeFull),
                "kWh", "VERIFIED_SOURCE_UNIT");
    }

    // BEMS source values are already kWh (user confirmed 2026-09-22).
    static BigDecimal toKwh(BigDecimal kwh) { return kwh; }

    static Indicator withCompleteness(Indicator indicator, boolean complete) {
        return indicator.value() != null && !complete
                ? new Indicator(indicator.value(), "PARTIAL") : indicator;
    }

    static Indicator reading(BigDecimal n) { return new Indicator(n, n == null ? "INCOMPLETE" : "READY"); }
    static Indicator change(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null) return reading(null);
        if (previous.signum() == 0) return current.signum() == 0 ? reading(BigDecimal.ZERO)
                : new Indicator(null, "ZERO_BASELINE");
        return reading(current.subtract(previous).multiply(BigDecimal.valueOf(100)).divide(previous, 2, RoundingMode.HALF_UP));
    }
    static Indicator share(BigDecimal current, BigDecimal total) {
        if (current == null || total == null) return reading(null);
        if (total.signum() == 0) return new Indicator(null, "ZERO_DENOMINATOR");
        return reading(current.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP));
    }
}
