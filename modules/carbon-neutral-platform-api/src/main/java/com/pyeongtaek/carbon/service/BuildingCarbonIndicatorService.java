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

/**
 * 건물 탄소 배출량 — 배출량산정_tool_수정.xlsx 의 식을 원천별로 적용해 tCO2eq 로 합산한다.
 * <ul>
 *   <li>BEMS 6종(전기·난방·전열·냉방·수도·가스)을 모두 kWh 로 받아 합산한다 (2026-09-22 단위 정정)</li>
 *   <li>합산한 사용량에 '3. 전기' H4:U4 의 배출계수만 적용한다 — 원천별로 계수를 나누지 않는다 (2026-09-16 사용자 결정)</li>
 * </ul>
 * <p>확인 필요로 남은 것: 해창중(2312)은 매시간 약 690만 원시 단위, 성동초(2326)는 수십만~수백만 원시 단위 가 들어와
 * 시간당 사용량이 아니라 누적 계량 지침일 수 있다. 사실이면 배출량과 평균이 그만큼 커진다 — G1 BEMS 업체 확인 대상.
 * 상세: docs/building-carbon-indicators.md
 */
@Service
public class BuildingCarbonIndicatorService {
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    /** BEMS 6종. 모두 kWh 로 들어오며 합산해 하나의 사용량으로 본다. */
    static final List<String> TYPES = List.of("electric", "heating", "elechot", "cold", "water", "gas");
    // 배출량산정_tool_수정.xlsx, '3. 전기' H4:U4; includes CH4/N2O GWP 21/310.
    static final BigDecimal ELECTRIC_FACTOR = new BigDecimal("0.0004594106");
    static final String ELECTRIC_SOURCE = "배출량산정_tool_수정.xlsx / 3. 전기 / H4:U4 (GWP CH4=21, N2O=310)";

    public record Amount(BigDecimal value, String status) {}
    /** Native mass follows workbook R/S/T; co2eqValue is always tCO2eq. */
    public record GasEmission(BigDecimal value, String unit, BigDecimal co2eqValue,
                              String co2eqUnit, String status) {}
    public record GasEmissions(GasEmission co2, GasEmission ch4, GasEmission n2o) {}
    /** 원천 하나(전기 또는 가스)의 사용량과 그 배출량. */
    public record Component(String type, BigDecimal usage, String usageUnit, int receivedCells,
                            String calculationStatus, String reason, BigDecimal emission,
                            String factorSource, GasEmissions gasEmissions) {}
    public record Result(String complexCode, String date, int throughHour, String timezone,
                         String unit, Amount carbonEmission, GasEmissions gasEmissions,
                         Amount averageCarbonEmission, GasEmissions averageGasEmissions,
                         int buildingCount, int includedBuildingCount, List<String> scopeCodes,
                         List<Component> components, String calculationBasis, List<String> sourceTypes,
                         Amount scopeCarbonEmission, Amount carbonEmissionSharePercent) {}

    @org.springframework.beans.factory.annotation.Autowired
    public BuildingCarbonIndicatorService(NamedParameterJdbcTemplate jdbc) {
        this(jdbc, Clock.system(ZoneId.of("Asia/Seoul")));
    }
    BuildingCarbonIndicatorService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc; this.clock = clock;
    }

    // 원천 유형마다 한 행씩 — 건물에 해당 유형 행이 없어도 (cells 0) 행이 나온다.
    static final String SQL = """
        SELECT c.complex_code, t.stat_type,
          count(v.value) FILTER (WHERE jsonb_typeof(v.value) = 'number') AS numeric_cells,
          sum(CASE WHEN jsonb_typeof(v.value) = 'number' THEN v.value::text::numeric END) AS total
        FROM g1.bems_complex c
        CROSS JOIN unnest(ARRAY[:types]) AS t(stat_type)
        LEFT JOIN g1.bems_stat_hourly h ON h.complex_code = c.complex_code
          AND h.val_date = :date AND h.stat_type = t.stat_type
        LEFT JOIN LATERAL jsonb_each(to_jsonb(h)) v ON v.key IN (:hours)
        WHERE c.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
        GROUP BY c.complex_code, t.stat_type ORDER BY c.complex_code, t.stat_type
        """;

    @Transactional(readOnly = true)
    public Result get(String code) {
        if (code == null || code.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "complexCode is required");
        var now = ZonedDateTime.now(clock).withZoneSameInstant(ZoneId.of("Asia/Seoul"));
        String date = now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE);
        var hours = new ArrayList<String>();
        for (int h = 0; h <= now.getHour(); h++) hours.add("val_" + h);
        var rows = jdbc.queryForList(SQL, Map.of("date", date, "hours", hours, "types", TYPES));
        var components = new TreeMap<String, List<Component>>();
        for (var row : rows) {
            int received = ((Number) row.get("numeric_cells")).intValue();
            BigDecimal raw = received == 0 ? null : (BigDecimal) row.get("total");
            String type = (String) row.get("stat_type");
            components.computeIfAbsent((String) row.get("complex_code"), k -> new ArrayList<>())
                    .add(component(type, raw, received, hours.size()));
        }
        var selectedComponents = components.get(code);
        if (selectedComponents == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected building is not in Pyeongtaek");

        var buildings = new TreeMap<String, Building>();
        components.forEach((k, cs) -> buildings.put(k, building(cs)));
        var selected = buildings.get(code);
        var known = buildings.values().stream().filter(b -> b.emission() != null).toList();
        BigDecimal averageEmission = mean(known.stream().map(Building::emission).toList());
        String averageStatus = averageEmission == null ? "NO_DATA" : known.size() == buildings.size()
                && known.stream().allMatch(b -> "READY".equals(b.status())) ? "READY" : "PARTIAL";
        var averageGases = meanGases(known.stream().map(Building::gases).toList(), averageStatus);
        BigDecimal scopeEmission = known.stream().map(Building::emission).reduce(BigDecimal::add).orElse(null);
        String scopeStatus = averageStatus;
        var share = BuildingEnergyIndicatorService.share(selected.emission(), scopeEmission);
        if (selected.emission() != null && scopeEmission != null && scopeEmission.signum() != 0) {
            // Preserve small positive ratios for the UI; formatting decides the displayed precision.
            share = new BuildingEnergyIndicatorService.Indicator(
                    selected.emission().multiply(BigDecimal.valueOf(100)).divide(scopeEmission, 12, RoundingMode.HALF_UP), "READY");
        }
        String shareStatus = share.value() == null ? share.status()
                : "READY".equals(selected.status()) && "READY".equals(scopeStatus) ? "READY" : "PARTIAL";
        return new Result(code, date, now.getHour(), "Asia/Seoul", "tCO2eq",
                new Amount(selected.emission(), selected.status()), selected.gases(),
                new Amount(averageEmission, averageStatus), averageGases,
                buildings.size(), known.size(), List.copyOf(buildings.keySet()), selectedComponents,
                "ALL_TYPES_WITH_WORKBOOK_ELECTRICITY_FACTORS", TYPES,
                new Amount(scopeEmission, scopeStatus), new Amount(share.value(), shareStatus));
    }

    /** 건물 합계 — 값이 있는 원천의 배출량만 더한다. 원천 하나라도 빠지거나 부분 수신이면 PARTIAL. */
    record Building(BigDecimal emission, String status, GasEmissions gases) {}

    static Building building(List<Component> components) {
        var known = components.stream().filter(c -> c.emission() != null).toList();
        if (known.isEmpty()) return new Building(null, "NO_DATA", gases(null, null, null, "NO_DATA"));
        String status = known.size() == components.size()
                && known.stream().allMatch(c -> "READY".equals(c.calculationStatus())) ? "READY" : "PARTIAL";
        var gases = sumGases(known.stream().map(Component::gasEmissions).toList(), status);
        return new Building(total(gases), status, gases);
    }

    // Null facilities do not dilute the mean; a measured zero remains in the denominator.
    static BigDecimal mean(List<BigDecimal> values) {
        var known = values.stream().filter(Objects::nonNull).toList();
        return known.isEmpty() ? null : known.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(known.size()), 12, RoundingMode.HALF_UP);
    }

    static BigDecimal total(GasEmissions gases) {
        return gases.co2().co2eqValue() == null ? null : gases.co2().co2eqValue()
                .add(gases.ch4().co2eqValue()).add(gases.n2o().co2eqValue());
    }

    static Component component(String type, BigDecimal kwh, int received, int expected) {
        String status = kwh == null ? "NO_DATA" : received < expected ? "PARTIAL" : "READY";
        var gases = electricGases(kwh, status);
        return new Component(type, kwh, "kWh", received, status,
                kwh == null ? "DB 집계 구간에 사용량 수치 없음" : null,
                total(gases), ELECTRIC_SOURCE, gases);
    }


    /** 가스별 값은 DB 에 저장하지 않고 사용량(kWh)으로 계산한다. R = H*O/1000 tCO2; S·T 는 kg. */
    static GasEmissions electricGases(BigDecimal kwh, String status) {
        if (kwh == null) return gases(null, null, null, status);
        return gases(kwh.multiply(new BigDecimal("0.4567")).movePointLeft(3),
                kwh.multiply(new BigDecimal("0.0036")).movePointLeft(3),
                kwh.multiply(new BigDecimal("0.0085")).movePointLeft(3), status);
    }

    /** co2 는 tCO2, ch4·n2o 는 kg 원질량. co2eq 는 GWP 21/310 으로 환산한다. */
    static GasEmissions gases(BigDecimal co2, BigDecimal ch4, BigDecimal n2o, String status) {
        return new GasEmissions(new GasEmission(co2, "tCO2", co2, "tCO2eq", status),
                new GasEmission(ch4, "kgCH4", ch4 == null ? null : ch4.multiply(BigDecimal.valueOf(21)).movePointLeft(3), "tCO2eq", status),
                new GasEmission(n2o, "kgN2O", n2o == null ? null : n2o.multiply(BigDecimal.valueOf(310)).movePointLeft(3), "tCO2eq", status));
    }

    static GasEmissions sumGases(List<GasEmissions> list, String status) {
        return gases(sum(list, g -> g.co2().value()), sum(list, g -> g.ch4().value()), sum(list, g -> g.n2o().value()), status);
    }

    static GasEmissions meanGases(List<GasEmissions> list, String status) {
        return gases(mean(list.stream().map(g -> g.co2().value()).toList()),
                mean(list.stream().map(g -> g.ch4().value()).toList()),
                mean(list.stream().map(g -> g.n2o().value()).toList()), status);
    }

    private static BigDecimal sum(List<GasEmissions> list, java.util.function.Function<GasEmissions, BigDecimal> pick) {
        return list.stream().map(pick).filter(Objects::nonNull).reduce(BigDecimal::add).orElse(null);
    }
}
