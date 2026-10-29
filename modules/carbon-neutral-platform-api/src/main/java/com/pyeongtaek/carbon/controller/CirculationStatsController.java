package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionDaily;
import com.pyeongtaek.carbon.entity.petlang.PetlangMachine;
import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionDailyRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionMonthlyRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineRepository;
import com.pyeongtaek.carbon.service.HomeYear;
import com.pyeongtaek.carbon.service.PetCollectionCalculation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class CirculationStatsController {

    private final PetlangMachineRepository petlangMachineRepository;
    private final PetlangCollectionDailyRepository petlangCollectionDailyRepository;
    private final PetlangCollectionMonthlyRepository petlangCollectionMonthlyRepository;

    @GetMapping("/circulation")
    public Map<String, Object> getCirculationStats(
            @RequestParam(required = false) String machineCodes,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false, defaultValue = "monthly") String periodType
    ) {
        if (machineCodes == null || machineCodes.isBlank()) {
            return emptyResponse();
        }

        List<String> codes = Arrays.stream(machineCodes.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (codes.isEmpty()) return emptyResponse();

        Map<String, String> nameMap = petlangMachineRepository.findAllById(codes).stream()
                .collect(Collectors.toMap(PetlangMachine::getMachineCode, PetlangMachine::getName));

        if ("yearly".equals(periodType)) {
            LocalDate today = HomeYear.today();
            int fromYear = (from != null && !from.isBlank()) ? Integer.parseInt(from) : today.getYear();
            int toYear   = (to   != null && !to.isBlank())   ? Integer.parseInt(to)   : today.getYear();
            HomeYear.resolve(fromYear, today);
            HomeYear.resolve(toYear, today);
            if (toYear < fromYear) return emptyResponse();

            var records = petlangCollectionMonthlyRepository.monthlyTotalsByMachine(codes, fromYear + "01", toYear + "12");
            return buildYearlyResponse(records, nameMap);
        } else if ("daily".equals(periodType)) {
            LocalDate fromDate = LocalDate.parse(from);
            LocalDate toDate = LocalDate.parse(to);
            var records = petlangCollectionDailyRepository.findByMachineCodeInAndCollectionDateBetween(codes, fromDate, toDate);
            return buildMonthlyResponse(records, nameMap);
        } else {
            YearMonth fromYM = (from != null && !from.isBlank()) ? YearMonth.parse(from) : YearMonth.now();
            YearMonth toYM   = (to   != null && !to.isBlank())   ? YearMonth.parse(to)   : YearMonth.now();

            var records = petlangCollectionMonthlyRepository.monthlyTotalsByMachine(codes,
                    fromYM.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM")),
                    toYM.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM")));
            var result = buildYearlyResponse(records, nameMap);
            Map<String, Long> monthTotals = new TreeMap<>();
            for (var record : records) monthTotals.merge((String) record.get("ym"),
                    ((Number) record.get("quantity")).longValue(), Long::sum);
            result.put("chartLabels", new ArrayList<>(monthTotals.keySet()));
            result.put("chartData", new ArrayList<>(monthTotals.values()));
            return result;
        }
    }

    private Map<String, Object> buildMonthlyResponse(List<PetlangCollectionDaily> records, Map<String, String> nameMap) {
        long totalWeight = records.stream().mapToLong(r -> r.getTotalWeight()).sum();
        long totalQty    = records.stream().mapToLong(r -> r.getTotalQuantity()).sum();

        // Chart: 검색 범위 내 월별 합계 (순서대로 막대)
        Map<String, Long> monthTotals = new TreeMap<>();
        for (PetlangCollectionDaily r : records) {
            String ym = r.getCollectionDate().getYear() + "-" + String.format("%02d", r.getCollectionDate().getMonthValue());
            monthTotals.merge(ym, (long) r.getTotalQuantity(), Long::sum);
        }
        List<Long> chartData     = new ArrayList<>(monthTotals.values());
        List<String> chartLabels = new ArrayList<>(monthTotals.keySet());

        // Table: group by (machineCode, YYYY-MM)
        Map<String, Map<Integer, Integer>> tableMap = new LinkedHashMap<>();
        Map<String, String> rowDevice = new LinkedHashMap<>();
        Map<String, String> rowDate   = new LinkedHashMap<>();

        for (PetlangCollectionDaily r : records) {
            String ym     = r.getCollectionDate().getYear() + "-" + String.format("%02d", r.getCollectionDate().getMonthValue());
            String rowKey = r.getMachineCode() + "|" + ym;
            rowDevice.putIfAbsent(rowKey, nameMap.getOrDefault(r.getMachineCode(), r.getMachineCode()));
            rowDate.putIfAbsent(rowKey, ym);
            tableMap.computeIfAbsent(rowKey, k -> new TreeMap<>())
                    .merge(r.getCollectionDate().getDayOfMonth(), r.getTotalQuantity(), Integer::sum);
        }

        List<Map<String, String>> tableRows = buildRows(tableMap, rowDevice, rowDate, 31);

        return buildResult(totalWeight, totalQty, chartData, chartLabels, tableRows,
                records.stream().map(PetlangCollectionDaily::getCarbonReductionTco2eq)
                        .filter(java.util.Objects::nonNull).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
    }

    /** records: {machine_code, ym(yyyyMM), quantity, weight_g} */
    private Map<String, Object> buildYearlyResponse(List<Map<String, Object>> records, Map<String, String> nameMap) {
        long totalWeight = records.stream().mapToLong(r -> ((Number) r.get("weight_g")).longValue()).sum();
        long totalQty    = records.stream().mapToLong(r -> ((Number) r.get("quantity")).longValue()).sum();

        // Chart: 검색 범위 내 연도별 합계 (순서대로 막대)
        Map<String, Long> yearTotals = new TreeMap<>();
        for (var r : records) {
            String year = ((String) r.get("ym")).substring(0, 4);
            yearTotals.merge(year, ((Number) r.get("quantity")).longValue(), Long::sum);
        }
        List<Long> chartData     = new ArrayList<>(yearTotals.values());
        List<String> chartLabels = new ArrayList<>(yearTotals.keySet());

        // Table: group by (machineCode, YYYY)
        Map<String, Map<Integer, Integer>> tableMap = new LinkedHashMap<>();
        Map<String, String> rowDevice = new LinkedHashMap<>();
        Map<String, String> rowDate   = new LinkedHashMap<>();

        for (var r : records) {
            String ym     = (String) r.get("ym");
            String code   = (String) r.get("machine_code");
            String year   = ym.substring(0, 4);
            int    month  = Integer.parseInt(ym.substring(4, 6));
            String rowKey = code + "|" + year;
            rowDevice.putIfAbsent(rowKey, nameMap.getOrDefault(code, code));
            rowDate.putIfAbsent(rowKey, year);
            tableMap.computeIfAbsent(rowKey, k -> new TreeMap<>())
                    .merge(month, ((Number) r.get("quantity")).intValue(), Integer::sum);
        }

        List<Map<String, String>> tableRows = buildRows(tableMap, rowDevice, rowDate, 12);

        return buildResult(totalWeight, totalQty, chartData, chartLabels, tableRows,
                records.stream().map(r -> (java.math.BigDecimal)r.get("carbon_reduction_tco2eq"))
                        .filter(java.util.Objects::nonNull).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
    }

    private List<Map<String, String>> buildRows(
            Map<String, Map<Integer, Integer>> tableMap,
            Map<String, String> rowDevice,
            Map<String, String> rowDate,
            int colCount
    ) {
        List<Map<String, String>> tableRows = new ArrayList<>();
        for (String rowKey : tableMap.keySet()) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("device", rowDevice.get(rowKey));
            row.put("date", rowDate.get(rowKey));
            Map<Integer, Integer> colMap = tableMap.get(rowKey);
            for (int i = 1; i <= colCount; i++) {
                row.put("d" + i, String.valueOf(colMap.getOrDefault(i, 0)));
            }
            tableRows.add(row);
        }
        return tableRows;
    }

    private Map<String, Object> buildResult(
            long totalWeightGrams, long totalQty,
            List<Long> chartData, List<String> chartLabels,
            List<Map<String, String>> tableRows, java.math.BigDecimal carbonReduction
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", Map.of(
                "totalCollection", PetCollectionCalculation.weightKg(totalWeightGrams).toPlainString(),
                "totalInput", String.valueOf(totalQty),
                "co2Reduction", carbonReduction.toPlainString()
        ));
        result.put("chartData", chartData);
        result.put("chartLabels", chartLabels);
        result.put("tableRows", tableRows);
        return result;
    }

    private Map<String, Object> emptyResponse() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", Map.of("totalCollection", "0", "totalInput", "0", "co2Reduction", "0"));
        result.put("chartData", List.of());
        result.put("chartLabels", List.of());
        result.put("tableRows", List.of());
        return result;
    }
}
