package com.pyeongtaek.carbon.service;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Pure validation: zero is data; missing/invalid values are never turned into zero. */
final class SolarHourlyQuality {
    record Key(int plant, LocalDateTime time) {}
    record Result(List<Map<String,Object>> accepted, int expected, int received, int missing,
                  int invalid, Map<String,Object> details) {
        String status() {
            if (invalid > 0) return "ANOMALOUS";
            if (missing > 0 || received == 0) return "PARTIAL";
            return "SUCCESS";
        }
    }

    static Result check(LocalDate day, int hours, Set<Integer> expectedPlants,
                        List<Map<String,Object>> source, Map<Key,BigDecimal> storedCounters) {
        var rows = new LinkedHashMap<Key,Map<String,Object>>();
        var duplicates = new HashSet<Key>();
        var issues = new ArrayList<Map<String,Object>>();
        int invalid = 0;
        for (var raw : source) {
            try {
                int plant = new BigDecimal(raw.get("plant_seq").toString()).intValueExact();
                LocalDateTime time = LocalDateTime.parse(raw.get("sum_dt").toString().replace(' ', 'T'));
                if (!time.toLocalDate().equals(day) || time.getMinute() != 0 || time.getSecond() != 0
                        || time.getNano() != 0 || !expectedPlants.contains(plant) || time.getHour() >= hours)
                    throw new IllegalArgumentException("OUT_OF_RANGE");
                var row = new HashMap<String,Object>(raw);
                row.put("plant_seq",plant); row.put("sum_dt",time);
                row.put("pow_gen",decimal(raw.get("pow_gen")));
                if (row.get("pow_gen") == null) throw new IllegalArgumentException("MISSING_PRODUCTION");
                row.put("pow_accum_gen",decimal(raw.get("pow_accum_gen")));
                var key = new Key(plant,time);
                if (rows.putIfAbsent(key,row) != null) {
                    duplicates.add(key); invalid++;
                    issue(issues,"DUPLICATE",plant,time.toString());
                }
            } catch (RuntimeException e) {
                invalid++;
                issue(issues,"INVALID_ROW",raw.get("plant_seq"),raw.get("sum_dt"));
            }
        }
        for (var key : duplicates) { rows.remove(key); invalid++; }
        // Use only adjacent meter readings; never compare across a missing hour or sum cumulative readings.
        var rejected = new HashSet<Key>();
        for (var entry : rows.entrySet()) {
            var key = entry.getKey(); var row = entry.getValue();
            var previousKey = new Key(key.plant(),key.time().minusHours(1));
            var previousRow = rows.get(previousKey);
            var prior = previousRow == null ? storedCounters.get(previousKey)
                : (BigDecimal)previousRow.get("pow_accum_gen");
            var counter = (BigDecimal)row.get("pow_accum_gen");
            if (prior != null && counter != null && counter.subtract(prior)
                    .subtract((BigDecimal)row.get("pow_gen")).abs().compareTo(BigDecimal.ONE) > 0) {
                rejected.add(key); invalid++;
                issue(issues,"COUNTER_MISMATCH",key.plant(),key.time().toString());
            }
        }
        rejected.forEach(rows::remove);
        var missingByPlant = new LinkedHashMap<String,List<Integer>>();
        int missing = 0;
        for (int plant : new TreeSet<>(expectedPlants)) {
            var absent = new ArrayList<Integer>();
            for (int h=0; h<hours; h++) if (!rows.containsKey(new Key(plant,day.atTime(h,0)))) absent.add(h);
            if (!absent.isEmpty()) { missing += absent.size(); missingByPlant.put(Integer.toString(plant),absent); }
        }
        return new Result(List.copyOf(rows.values()),expectedPlants.size()*hours,rows.size(),missing,invalid,
            Map.of("missingHoursByPlant",missingByPlant,"issues",issues,"issueSamplesLimitedTo",100));
    }

    private static void issue(List<Map<String,Object>> issues, String code, Object plant, Object time) {
        if (issues.size()<100) issues.add(Map.of("code",code,"plantSeq",String.valueOf(plant),"time",String.valueOf(time)));
    }
    static BigDecimal decimal(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return new BigDecimal(value.toString());
    }
}
