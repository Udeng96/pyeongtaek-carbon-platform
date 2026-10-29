package com.pyeongtaek.carbon.service;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static com.pyeongtaek.carbon.service.BuildingCarbonIndicatorService.*;

/** Solar generation displaces grid electricity under the user-selected workbook method. */
@Service
public class SolarCarbonIndicatorService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public SolarCarbonIndicatorService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.system(ZoneId.of("Asia/Seoul")));
    }
    SolarCarbonIndicatorService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc; this.clock = clock;
    }
    public record Result(int plantSeq, String date, int throughHour, String timezone,
                         String unit, BigDecimal productionKwh, Amount carbonReduction,
                         GasEmissions gasEmissions, Amount averageCarbonReduction,
                         GasEmissions averageGasEmissions,
                         int plantCount, int includedPlantCount,
                         List<Integer> scopePlantSeqs, BigDecimal factorTco2eqPerKwh, String factorSource) {}
    static final String SQL = """
        SELECT p.plant_seq, count(h.pow_gen) AS cells,
          count(DISTINCT date_trunc('hour', h.sum_dt)) FILTER (WHERE h.pow_gen IS NOT NULL) AS hours,
          sum(h.pow_gen) AS total
        FROM g1.krems_plant p
        LEFT JOIN g1.krems_stat_hourly h ON h.plant_seq = p.plant_seq
          AND h.sum_dt >= :start AND h.sum_dt < :end
        WHERE upper(p.energy_src) = 'PV'
          AND p.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
        GROUP BY p.plant_seq ORDER BY p.plant_seq
        """;

    @Transactional(readOnly = true)
    public Result get(int plantSeq) {
        if (plantSeq <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid plantSeq is required");
        var now = ZonedDateTime.now(clock).withZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDateTime();
        var start = now.toLocalDate().atStartOfDay();
        // 생산량 카드(SolarEnergyIndicatorService)와 같은 기준 — 선택 발전소의 마지막 수신 시각까지만 집계한다.
        var through = now;
        var latest = jdbc.queryForObject("""
            SELECT max(sum_dt) FROM g1.krems_stat_hourly
            WHERE plant_seq = :seq AND pow_gen IS NOT NULL AND sum_dt <= :now AND sum_dt >= :start
            """, Map.of("seq", plantSeq, "now", now, "start", start), java.sql.Timestamp.class);
        if (latest != null) through = latest.toLocalDateTime();
        int throughHour = through.getHour();
        var rows = jdbc.queryForList(SQL, Map.of("start", start, "end", start.plusHours(throughHour + 1)));
        var values = new TreeMap<Integer, BigDecimal>();
        var complete = new HashSet<Integer>();
        var plantGases = new TreeMap<Integer, GasEmissions>();
        for (var row : rows) {
            int seq = ((Number) row.get("plant_seq")).intValue();
            int cells = ((Number) row.get("cells")).intValue();
            int hours = ((Number) row.get("hours")).intValue();
            values.put(seq, cells == 0 ? null : ((BigDecimal) row.get("total")).movePointLeft(3));
            if (cells == throughHour + 1 && hours == cells) complete.add(seq);
            plantGases.put(seq, electricGases(values.get(seq),
                    cells == 0 ? "NO_DATA" : complete.contains(seq) ? "READY" : "PARTIAL"));
        }
        if (!values.containsKey(plantSeq)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected plant is not a Pyeongtaek PV plant");
        var selected = values.get(plantSeq);
        String status = selected == null ? "NO_DATA" : complete.contains(plantSeq) ? "READY" : "PARTIAL";
        var gases = plantGases.get(plantSeq);
        var known = values.values().stream().filter(Objects::nonNull).toList();
        var average = mean(known);
        String averageStatus = average == null ? "NO_DATA" : complete.size() == values.size() ? "READY" : "PARTIAL";
        var averageGases = meanGases(plantGases.values().stream()
                .filter(g -> g.co2().value() != null).toList(), averageStatus);
        return new Result(plantSeq, now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE), throughHour,
                "Asia/Seoul", "tCO2eq", selected, new Amount(total(gases), status), gases,
                new Amount(total(averageGases), averageStatus), averageGases,
                values.size(), known.size(), List.copyOf(values.keySet()), ELECTRIC_FACTOR,
                "배출량산정_tool_수정.xlsx / 3. 전기 / H4:U4 (GWP CH4=21, N2O=310); 발전량의 계통전력 대체 기준");
    }
}
