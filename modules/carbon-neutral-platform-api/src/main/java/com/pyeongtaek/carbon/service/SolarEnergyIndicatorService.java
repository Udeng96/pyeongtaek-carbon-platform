package com.pyeongtaek.carbon.service;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Read stored interval production only; cumulative meter readings must never be summed. */
@Service
public class SolarEnergyIndicatorService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public SolarEnergyIndicatorService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.system(ZoneId.of("Asia/Seoul")));
    }
    SolarEnergyIndicatorService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc; this.clock = clock;
    }

    public record Indicator(BigDecimal value, String status) {}
    public record Result(int plantSeq, String date, int throughHour, String timezone,
                         String basis, String unit, List<Integer> scopePlantSeqs,
                         Indicator production, Indicator previousProduction,
                         Indicator changePercent, Indicator scopeProduction,
                         Indicator productionSharePercent, Indicator scopeAverageProduction) {}

    static final String SQL = """
        WITH days AS (SELECT CAST(:start AS timestamp) AS start_at
                      UNION ALL SELECT CAST(:previousStart AS timestamp))
        SELECT p.plant_seq, d.start_at::date::text AS day,
               count(h.pow_gen) AS cells,
               count(DISTINCT date_trunc('hour', h.sum_dt)) FILTER (WHERE h.pow_gen IS NOT NULL) AS hours,
               sum(h.pow_gen) AS total
        FROM g1.krems_plant p CROSS JOIN days d
        LEFT JOIN g1.krems_stat_hourly h ON h.plant_seq = p.plant_seq
          AND h.sum_dt >= d.start_at AND h.sum_dt < d.start_at + (:hourCount * interval '1 hour')
        WHERE p.plant_seq IN (:seqs) AND upper(p.energy_src) = 'PV'
        GROUP BY p.plant_seq, d.start_at ORDER BY p.plant_seq, d.start_at
        """;

    @Transactional(readOnly = true)
    public Result get(int plantSeq, List<Integer> requestedSeqs, String basis) {
        if (plantSeq <= 0 || requestedSeqs == null || requestedSeqs.isEmpty() || requestedSeqs.size() > 500
                || requestedSeqs.stream().anyMatch(s -> s == null || s <= 0) || !requestedSeqs.contains(plantSeq)
                || !("today".equals(basis) || "latest".equals(basis))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid plantSeq, 1–500 scope plantSeqs and today/latest basis are required");
        }
        var now = ZonedDateTime.now(clock).withZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDateTime();
        var through = now;
        // Compare only through the selected plant's latest received hour, not an unreceived current hour.
        var latest = jdbc.queryForObject("""
            SELECT max(sum_dt) FROM g1.krems_stat_hourly
            WHERE plant_seq = :seq AND pow_gen IS NOT NULL AND sum_dt <= :now
              AND (:latest OR sum_dt >= :start)
            """, Map.of("seq", plantSeq, "now", now, "start", now.toLocalDate().atStartOfDay(),
                "latest", "latest".equals(basis)), java.sql.Timestamp.class);
        if (latest != null) through = latest.toLocalDateTime();
        var date = through.toLocalDate();
        var params = new HashMap<String,Object>();
        params.put("start", date.atStartOfDay());
        params.put("previousStart", date.minusDays(1).atStartOfDay());
        params.put("hourCount", through.getHour() + 1);
        params.put("seqs", requestedSeqs.stream().distinct().toList());
        var current = new TreeMap<Integer,BigDecimal>();
        var previous = new TreeMap<Integer,BigDecimal>();
        var complete = new HashSet<Integer>();
        var previousComplete = new HashSet<Integer>();
        for (var row : jdbc.queryForList(SQL, params)) {
            int seq = ((Number)row.get("plant_seq")).intValue();
            boolean today = date.toString().equals(row.get("day"));
            int cells = ((Number)row.get("cells")).intValue();
            int hours = ((Number)row.get("hours")).intValue();
            // Existing KREMS integrations use Wh. Excel '3. 전기' I7 uses kWh.
            BigDecimal total = cells == 0 ? null : ((BigDecimal)row.get("total")).movePointLeft(3);
            (today ? current : previous).put(seq, total);
            if (cells == through.getHour() + 1 && hours == cells)
                (today ? complete : previousComplete).add(seq);
        }
        if (!current.containsKey(plantSeq))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected plant is not a registered PV plant in the display scope");
        var value = current.get(plantSeq);
        var prior = previous.get(plantSeq);
        var known = current.values().stream().filter(Objects::nonNull).toList();
        var total = known.stream().reduce(BigDecimal::add).orElse(null);
        // 표시 대상 발전소 평균. 미수신 발전소는 분모에서 제외한다.
        var average = total == null ? null : total.divide(BigDecimal.valueOf(known.size()), 3, RoundingMode.HALF_UP);
        boolean scopeFull = complete.size() == current.size();
        return new Result(plantSeq, date.format(DateTimeFormatter.BASIC_ISO_DATE), through.getHour(),
            "Asia/Seoul", basis, "kWh", List.copyOf(current.keySet()),
            reading(value, complete.contains(plantSeq)), reading(prior, previousComplete.contains(plantSeq)),
            change(value, prior, complete.contains(plantSeq) && previousComplete.contains(plantSeq)),
            reading(total, scopeFull), share(value, total, complete.contains(plantSeq) && scopeFull),
            reading(average, scopeFull));
    }

    static Indicator reading(BigDecimal value, boolean complete) {
        return new Indicator(value, value == null ? "INCOMPLETE" : complete ? "READY" : "PARTIAL");
    }
    static Indicator change(BigDecimal value, BigDecimal prior, boolean complete) {
        if (value == null || prior == null) return reading(null, false);
        if (prior.signum() == 0) return value.signum() == 0 ? reading(BigDecimal.ZERO, complete)
            : new Indicator(null, "ZERO_BASELINE");
        return reading(value.subtract(prior).multiply(BigDecimal.valueOf(100)).divide(prior, 2, RoundingMode.HALF_UP), complete);
    }
    static Indicator share(BigDecimal value, BigDecimal total, boolean complete) {
        if (value == null || total == null) return reading(null, false);
        if (total.signum() == 0) return new Indicator(null, "ZERO_DENOMINATOR");
        return reading(value.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP), complete);
    }
}
