package com.pyeongtaek.carbon.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Profile("dev")
@RestController
@RequestMapping("/api/stats")
@lombok.RequiredArgsConstructor
public class StatsController {
    private final com.pyeongtaek.carbon.service.HomeCarbonReductionService homeCarbon;
    private final com.pyeongtaek.carbon.service.PetlangCollectionSyncService petCollection;
    private final com.pyeongtaek.carbon.service.CitizenStatsService citizenStats;
    private final com.pyeongtaek.carbon.service.EnergyIndependenceService energyIndependence;
    private final com.pyeongtaek.carbon.service.DeviceHealthService deviceHealth;

    // ─── 에너지 ───────────────────────────────────────────────────────────────

    @GetMapping("/energy")
    public Map<String, Object> getEnergyStats() {
        List<Map<String, Object>> productionSeries = List.of(
            series("태양광",    List.of(9800, 8500, 8200, 6300, 8100, 9000, 8700, 8200, 8400, 9800, 8200, 8200)),
            series("태양열",    List.of(5500, 5000, 5700, 5700, 5500, 5900, 4500, 6300, 6200, 5900, 6200, 6200)),
            series("지열",      List.of(5000, 4800, 4500, 3600, 4800, 4600, 4600, 4200, 4600, 4500, 4500, 6300)),
            series("연료전지",  List.of(2800, 2800, 2800, 2800, 3900, 3900, 3000, 3100, 3500, 3900, 3100, 4200)),
            series("풍력",      List.of(1700, 1800, 1800, 1800, 1800,  800,  700, 1300,  800,  800,  800,  400))
        );

        List<Map<String, Object>> consumptionSeries = List.of(
            series("태양광",    List.of(8800, 7500, 7200, 5300, 7100, 8000, 7700, 7200, 7400, 8800, 7200, 7200)),
            series("태양열",    List.of(4500, 4000, 4700, 4700, 4500, 4900, 3500, 5300, 5200, 4900, 5200, 5200)),
            series("지열",      List.of(4000, 3800, 3500, 2600, 3800, 3600, 3600, 3200, 3600, 3500, 3500, 5300)),
            series("연료전지",  List.of(1800, 1800, 1800, 1800, 2900, 2900, 2000, 2100, 2500, 2900, 2100, 3200)),
            series("풍력",      List.of( 700,  800,  800,  800,  800,  800,  700,  300,  800,  800,  800,  400))
        );

        List<Map<String, String>> tableRows = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("building", "UACAM-TRV-" + (26123 + i));
            row.put("date", "2024-01");
            for (int c = 1; c <= 13; c++) row.put("col" + c, "100.00");
            tableRows.add(row);
        }

        Map<String, Object> productionStats = new LinkedHashMap<>();
        productionStats.put("goalValue", "340");
        productionStats.put("goalUnit", "GWh/년");
        productionStats.put("achieveRate", 72);
        productionStats.put("achieveRateDisplay", "72%");
        productionStats.put("totalGwh", "245");
        productionStats.put("perAreaKwh", "0.54");
        productionStats.put("independenceRate", "14.3");

        Map<String, Object> consumptionStats = new LinkedHashMap<>();
        consumptionStats.put("goalValue", "1,500");
        consumptionStats.put("goalUnit", "GWh/년");
        consumptionStats.put("achieveRate", 65);
        consumptionStats.put("achieveRateDisplay", "65%");
        consumptionStats.put("totalGwh", "1,714");
        consumptionStats.put("perAreaKwh", "3.74");
        consumptionStats.put("independenceRate", "81.6");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productionSeries", productionSeries);
        result.put("consumptionSeries", consumptionSeries);
        result.put("tableRows", tableRows);
        result.put("productionStats", productionStats);
        result.put("consumptionStats", consumptionStats);
        return result;
    }


    // ─── 시민참여 ─────────────────────────────────────────────────────────────

    @GetMapping("/citizen")
    public ResponseEntity<Map<String, Object>> getCitizenStats(
        @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(name = "projects", defaultValue = "") String projects) {
        if ((from == null) != (to == null) || (from != null && to.isBefore(from))) {
            return ResponseEntity.badRequest().body(Map.of("message", "조회 기간을 확인해 주세요."));
        }
        Set<String> selected = Arrays.stream(projects.split(",")).filter(p -> !p.isBlank()).collect(Collectors.toSet());
        if (!Set.of("g1", "g3", "g4").containsAll(selected)) {
            return ResponseEntity.badRequest().body(Map.of("message", "조회 사업을 확인해 주세요."));
        }
        return ResponseEntity.ok(citizenStats.stats(from, to, selected));
    }

    // ─── 홈 대시보드 ──────────────────────────────────────────────────────────

    @GetMapping("/home")
    public Map<String, Object> getHomeStats(@RequestParam(required = false) Integer year) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 감축 달성도는 발주처 확정 목표가 없어 기획안 값을 그대로 둔다.
        result.put("achievementRate", 67.3);
        result.put("dataHealth", deviceHealth.summary(deviceHealth.devices()));
        var today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        result.put("citizenParticipation", citizenStats.stats(today.withDayOfYear(1), today, Set.of()).get("summary"));
        var pet = petCollection.getYearlyTotalStats(year);
        var circulation = new LinkedHashMap<String,Object>();
        circulation.put("co2Reduction",pet.get("co2Reduction"));
        circulation.put("recyclingWeight",pet.get("totalWeightKg"));
        circulation.put("wasteWeight",null);
        result.put("resourceCirculation",circulation);
        result.put("energyIndependence", Map.of("rate", "14.3"));
        result.put("carbonReduction", homeCarbon.get(year));
        return result;
    }

    // ─── 경기도 시·군 배출량·저감량 비교 ─────────────────────────────────────

    @GetMapping("/sigun-comparison")
    public Map<String, Object> getSigunComparison() {
        List<Map<String, Object>> items = List.of(
            sigun("수원시",   2150000, 87400),
            sigun("성남시",   1820000, 73200),
            sigun("고양시",   1980000, 82300),
            sigun("용인시",   1320000, 54100),
            sigun("화성시",   1050000, 43800),
            sigun("부천시",   1680000, 68500),
            sigun("안산시",   1450000, 59700),
            sigun("안양시",    950000, 41200),
            sigun("시흥시",    890000, 38400),
            sigun("의정부시",  890000, 38100),
            sigun("평택시",    412000, 38000),
            sigun("파주시",    760000, 32800),
            sigun("김포시",    680000, 29600),
            sigun("광주시",    520000, 22600),
            sigun("이천시",    580000, 25200),
            sigun("남양주시",  780000, 33600),
            sigun("안성시",    450000, 19700),
            sigun("양주시",    430000, 18900),
            sigun("구리시",    420000, 19400),
            sigun("군포시",    480000, 21700),
            sigun("하남시",    390000, 17900),
            sigun("의왕시",    320000, 14800),
            sigun("포천시",    380000, 16500),
            sigun("오산시",    310000, 14200),
            sigun("여주시",    310000, 13700),
            sigun("광명시",    620000, 28300),
            sigun("양평군",    250000, 11100),
            sigun("가평군",    210000,  9200),
            sigun("동두천시",  280000, 12800),
            sigun("연천군",    190000,  8400),
            sigun("과천시",    180000,  8200)
        );
        return Map.of("items", items);
    }

    // ─── 데이터 모니터링 ──────────────────────────────────────────────────────

    @GetMapping("/monitoring")
    public ResponseEntity<Map<String, Object>> getMonitoringStats(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "monthly") String periodType
    ) {
        if (!List.of("daily", "monthly", "yearly").contains(periodType) || (from == null) != (to == null)) {
            return ResponseEntity.badRequest().body(Map.of("message", "조회 기간을 확인해 주세요."));
        }
        if (from != null) {
            long count = "daily".equals(periodType) ? java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1 : java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(to)) + 1;
            if (to.isBefore(from) || (!"yearly".equals(periodType) && count > ("daily".equals(periodType) ? 90 : 6))) {
                return ResponseEntity.badRequest().body(Map.of("message", "검색가능한 기간수를 초과했습니다."));
            }
        }
        return ResponseEntity.ok(deviceHealth.monitoring(from, to));
    }

    private Map<String, Object> heatmapRow(String label, String type, int yIndex, List<Integer> values) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label); m.put("type", type); m.put("yIndex", yIndex); m.put("values", values);
        return m;
    }

    private Map<String, Object> resource(String name, String location, String time, String desc, String status, double lng, double lat) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("location", location); m.put("time", time); m.put("desc", desc);
        m.put("status", status); m.put("lng", lng); m.put("lat", lat);
        return m;
    }

    private Map<String, Object> sigun(String nm, int emission, int reduction) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sigunNm", nm);
        m.put("emission", emission);
        m.put("reduction", reduction);
        return m;
    }

    // ─── 탄소 배출 추가 ───────────────────────────────────────────────────────

    @GetMapping("/emissions-extra")
    public Map<String, Object> getEmissionsExtra(@RequestParam(required = false) Integer year) {
        var consumption = energyIndependence.getConsumption(year);
        var total = (java.math.BigDecimal) consumption.get("total");
        var rate = (java.math.BigDecimal) consumption.get("changeRate");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("energyYear", consumption.get("year"));
        result.put("energyTotalGwh", String.format("%,.0f", total.doubleValue()));
        result.put("energyTotalCompare", rate == null ? null : String.format("%+.1f%%", rate.doubleValue()));
        // 감축 목표는 발주처 확정 수치가 없어 기획안 값을 그대로 둔다.
        result.put("emissionTarget", Map.of(
            "rate", "78%", "target", "5,000,000 tonCO₂-eq/yr", "current", "412,000 tonCO₂-eq/yr"
        ));
        return result;
    }

    // ─── 탄소 흡수 추가 ───────────────────────────────────────────────────────

    @GetMapping("/absorption-extra")
    public Map<String, Object> getAbsorptionExtra() {
        return Map.of("carbonCapture", "127.4");
    }

    // ─── 탄소 저감 ────────────────────────────────────────────────────────────

    @GetMapping("/reduction")
    public Map<String, Object> getReductionStats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalReduction", "2,847");
        result.put("renewableEnergy", Map.of("value", "128.3", "compareValue", "+5.2"));
        result.put("greenReuse", Map.of(
            "wasteWeight", "2,840", "co2Reduction", "341", "compareValue", "-3.4"
        ));
        result.put("reductionGoal", Map.of(
            "target", "284,700", "buildingCount", "247", "greenReuseCount", "18"
        ));

        List<Map<String, Object>> tableGroups = new ArrayList<>();
        tableGroups.add(reductionTableGroup(
            List.of("25년", "26년", "27년", "28년", "29년"),
            List.of(
                tableRow("합계", true,  List.of("2,847", "2,706", "2,571", "2,442", "2,320")),
                tableRow("건물", false, List.of("1,127", "1,071", "1,017",   "967",   "918")),
                tableRow("수송", false, List.of("712",   "677",   "643",   "611",   "580")),
                tableRow("농축산", false, List.of("455", "432",   "411",   "390",   "371")),
                tableRow("폐기물", false, List.of("341", "324",   "308",   "293",   "278")),
                tableRow("흡수원", false, List.of("212", "202",   "192",   "181",   "173"))
            )
        ));
        tableGroups.add(reductionTableGroup(
            List.of("30년", "31년", "32년", "33년", "34년"),
            List.of(
                tableRow("합계", true,  List.of("2,204", "2,094", "1,989", "1,890", "1,796")),
                tableRow("건물", false, List.of("872",   "829",   "787",   "748",   "711")),
                tableRow("수송", false, List.of("551",   "524",   "498",   "473",   "449")),
                tableRow("농축산", false, List.of("352", "335",   "318",   "302",   "287")),
                tableRow("폐기물", false, List.of("264", "251",   "238",   "226",   "215")),
                tableRow("흡수원", false, List.of("165", "155",   "148",   "141",   "134"))
            )
        ));
        result.put("reductionGoalTable", tableGroups);

        result.put("reductionBySource", List.of(
            Map.of("source", "건물",   "value", 1127),
            Map.of("source", "수송",   "value", 712),
            Map.of("source", "농축산", "value", 455),
            Map.of("source", "폐기물", "value", 341),
            Map.of("source", "흡수원", "value", 212)
        ));

        List<Map<String, String>> reductionTableRows = new ArrayList<>();
        String[][] reductionSrc = {
            {"건물",   "1,127"}, {"수송",   "712"}, {"농축산", "455"},
            {"폐기물", "341"},   {"흡수원", "212"}
        };
        for (String[] s : reductionSrc) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("source", s[0]);
            row.put("value",  s[1]);
            reductionTableRows.add(row);
        }
        result.put("reductionTableRows", reductionTableRows);

        return result;
    }

    private Map<String, Object> reductionTableGroup(List<String> years, List<Map<String, Object>> rows) {
        return Map.of("years", years, "rows", rows);
    }

    private Map<String, Object> tableRow(String label, boolean isTotal, List<String> values) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label); m.put("isTotal", isTotal); m.put("values", values);
        return m;
    }

    // ─── 헬퍼 ─────────────────────────────────────────────────────────────────

    private Map<String, Object> series(String name, List<? extends Number> data) {
        return Map.of("name", name, "data", data);
    }

    private Map<String, Object> location(String name, int value, double pct, String color) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("value", value); m.put("pct", pct); m.put("color", color);
        return m;
    }

    private Map<String, Object> project(String name, int value, double pct, String label, String unit, String color) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("value", value); m.put("pct", pct);
        m.put("label", label); m.put("unit", unit); m.put("color", color);
        return m;
    }
}