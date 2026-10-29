package com.pyeongtaek.carbon.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 화면이 G1 API 를 직접 부르지 않도록, 적재된 BEMS·KREMS 통계를 G1 응답과 같은 모양으로 돌려준다.
 * 기간(from~to)을 한 번에 돌려주므로 화면은 유형당 한 번만 부른다.
 * <p>
 * 일별은 일별 저장자료, 월별·연간은 월별 저장자료만 사용한다. 다른 주기로 누락분을 보충하지 않는다.
 */
@Service
@RequiredArgsConstructor
public class G1StatQueryService {

    private final NamedParameterJdbcTemplate jdbc;

    static final Set<String> BEMS_TYPES = Set.of("electric", "heating", "elechot", "cold", "water", "gas");
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("yyyyMMddHH");

    /** {complex_code, val_date, val(kWh)} — G1 `stat/{da|mo}/{type}` 와 동일 필드. from~to 포함. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> bems(String period, String type, String from, String to) {
        if (!BEMS_TYPES.contains(type)) throw bad("지원하지 않는 BEMS 유형: " + type);
        return switch (period) {
            case "da" -> jdbc.queryForList("""
                SELECT complex_code, val_date, val
                FROM g1.bems_stat_daily
                WHERE val_date BETWEEN :from AND :to AND stat_type = :t ORDER BY val_date, complex_code
                """, Map.of("from", day(from).format(DAY), "to", day(to).format(DAY), "t", type));
            case "mo" -> jdbc.queryForList("""
                SELECT complex_code, val_date, val FROM g1.bems_stat_monthly
                WHERE val_date BETWEEN :from AND :to AND stat_type = :t ORDER BY val_date, complex_code
                """, Map.of("from", month(from).format(MONTH), "to", month(to).format(MONTH), "t", type));
            default -> throw bad("period 는 da 또는 mo 여야 한다");
        };
    }

    /** {plant_seq, sum_dt, pow_gen(Wh)} — G1 `stat/{ho|da|mo}/pv` 와 동일 필드. from~to 포함. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> krems(String period, String type, String from, String to) {
        if (!"pv".equals(type)) throw bad("지원하지 않는 KREMS 유형: " + type);
        switch (period) {
            case "ho" -> {
                return jdbc.queryForList("""
                    SELECT plant_seq, to_char(sum_dt, 'YYYY-MM-DD"T"HH24:MI:SS') AS sum_dt, pow_gen
                    FROM g1.krems_stat_hourly
                    WHERE sum_dt BETWEEN :from AND :to ORDER BY sum_dt, plant_seq
                    """, Map.of("from", hour(from), "to", hour(to)));
            }
            case "da" -> {
                return jdbc.queryForList("""
                    SELECT plant_seq, to_char(sum_dt, 'YYYY-MM-DD"T"HH24:MI:SS') AS sum_dt, pow_gen
                    FROM g1.krems_stat_daily
                    WHERE sum_dt >= :from AND sum_dt < :to ORDER BY sum_dt, plant_seq
                    """, Map.of("from", day(from).atStartOfDay(), "to", day(to).plusDays(1).atStartOfDay()));
            }
            case "mo" -> {
                YearMonth first = month(from), last = month(to);
                return jdbc.queryForList("""
                    SELECT plant_seq, to_char(sum_dt, 'YYYY-MM-DD"T"HH24:MI:SS') AS sum_dt, pow_gen
                    FROM g1.krems_stat_monthly
                    WHERE sum_dt >= :from AND sum_dt < :to ORDER BY sum_dt, plant_seq
                    """, Map.of("from", first.atDay(1).atStartOfDay(), "to", last.plusMonths(1).atDay(1).atStartOfDay()));
            }
            default -> throw bad("period 는 ho, da 또는 mo 여야 한다");
        }
    }

    /**
     * 통계 화면 에너지 자립률 — 선택 발전소 생산 Wh ÷ 평택 건물 소비 kWh(6종)를 Wh로 맞춘 값 × 100.
     * 소비 시설은 홈의 BemsStatMonthlyRepository와 동일한 주소 조건으로 제한한다.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> independence(String period, String from, String to, List<Integer> plantSeqs) {
        var selected = plantSeqs == null || plantSeqs.isEmpty() ? null : new HashSet<>(plantSeqs);
        BigDecimal production = krems(period, "pv", from, to).stream()
                .filter(r -> selected == null || selected.contains(((Number) r.get("plant_seq")).intValue()))
                .map(r -> (BigDecimal) r.get("pow_gen")).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var pyeongtaekCodes = new HashSet<>(jdbc.queryForList("""
                SELECT complex_code FROM g1.bems_complex
                WHERE addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
                """, Map.of()).stream().map(r -> r.get("complex_code")).toList());
        BigDecimal consumption = BigDecimal.ZERO;
        for (String type : BEMS_TYPES)
            for (var r : bems(period, type, from, to))
                if (pyeongtaekCodes.contains(r.get("complex_code")) && r.get("val") != null)
                    consumption = consumption.add((BigDecimal) r.get("val"));
        var result = new java.util.LinkedHashMap<String, Object>();
        result.put("productionWh", production);
        result.put("consumptionKwh", consumption);
        result.put("consumptionWh", consumption.movePointRight(3));
        // 소비량이 0이면 비율을 낼 수 없으므로 null (홈과 동일)
        result.put("rate", EnergyIndependenceService.calculateRate(production.movePointLeft(3), consumption));
        return result;
    }

    private static LocalDate day(String s) {
        if (s == null || !s.matches("\\d{8}")) throw bad("일별 기간은 yyyyMMdd 형식이어야 한다");
        return LocalDate.parse(s, DAY);
    }

    private static YearMonth month(String s) {
        if (s == null || !s.matches("\\d{6}")) throw bad("월별 기간은 yyyyMM 형식이어야 한다");
        return YearMonth.parse(s, MONTH);
    }

    private static LocalDateTime hour(String s) {
        if (s == null || !s.matches("\\d{10}")) throw bad("시간별 기간은 yyyyMMddHH 형식이어야 한다");
        return LocalDateTime.parse(s, HOUR);
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
