package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.enums.BemsType;
import com.pyeongtaek.carbon.enums.KremsType;
import com.pyeongtaek.carbon.enums.Period;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiLogService {

    private static final String JSON_BASE_DIR = "src/main/resources/json";

    private final ObjectMapper objectMapper;
    private final BemsService bemsService;
    private final KremsService kremsService;

    public Map<String, String> logAllApis() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        Path dir = Paths.get(JSON_BASE_DIR, today);
        try {
            Files.createDirectories(dir);
        } catch (Exception e) {
            log.error("[ApiLog] 디렉토리 생성 실패: {}", e.getMessage());
        }

        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String dateWithHour = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHH"));
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));

        Map<String, String> results = new LinkedHashMap<>();

        // BEMS
        results.put("bems_complex",
                save(dir, "bems_complex", () -> bemsService.getComplex(0, 100)));
        results.put("bems_electric_price",
                save(dir, "bems_electric_price", () -> bemsService.getElectricPrice(date, 0, 100)));

        for (Period period : Period.values()) {
            String searchDate = period == Period.MO ? month : date;
            for (BemsType type : BemsType.values()) {
                String key = "bems_stat_" + period.getCode() + "_" + type.getCode();
                results.put(key, save(dir, key,
                        () -> bemsService.getStat(period.getCode(), type.getCode(), searchDate, 0, 100)));
            }
        }

        // KREMS
        results.put("krems_plants",
                save(dir, "krems_plants", () -> kremsService.getPlants(0, 100)));

        for (Period period : Period.values()) {
            String searchDate = switch (period) {
                case HO -> dateWithHour;
                case DA -> date;
                case MO -> month;
            };
            for (KremsType type : KremsType.values()) {
                String key = "krems_stat_" + period.getCode() + "_" + type.getCode();
                results.put(key, save(dir, key,
                        () -> kremsService.getStat(period.getCode(), type.getCode(), searchDate, 0, 100)));
            }
        }

        log.info("[ApiLog] 완료 - 총 {}개 API 로깅", results.size());
        return results;
    }

    public Map<String, String> readLoggedApis(String date) {
        Path dir = Paths.get(JSON_BASE_DIR, date);
        Map<String, String> results = new LinkedHashMap<>();

        if (!Files.exists(dir)) {
            results.put("error", date + " 날짜의 로그가 존재하지 않습니다.");
            return results;
        }

        try (var stream = Files.list(dir)) {
            stream.filter(p -> p.toString().endsWith(".json"))
                    .sorted()
                    .forEach(p -> {
                        String name = p.getFileName().toString().replace(".json", "");
                        try {
                            results.put(name, Files.readString(p));
                        } catch (Exception e) {
                            results.put(name, "ERROR: " + e.getMessage());
                        }
                    });
        } catch (Exception e) {
            log.error("[ApiLog] {} 날짜 로그 읽기 실패: {}", date, e.getMessage());
            results.put("error", e.getMessage());
        }

        return results;
    }

    private <T> String save(Path dir, String name, Supplier<T> supplier) {
        try {
            T result = supplier.get();
            String pretty = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);
            Files.writeString(dir.resolve(name + ".json"), pretty);
            log.info("[ApiLog] {} 저장 완료", name);
            return "OK";
        } catch (Exception e) {
            log.error("[ApiLog] {} 실패: {}", name, e.getMessage());
            return "ERROR: " + e.getMessage();
        }
    }
}
