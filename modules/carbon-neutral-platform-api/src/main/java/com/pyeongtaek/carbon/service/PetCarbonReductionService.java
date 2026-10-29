package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionHourlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PetCarbonReductionService {
    private final PetlangCollectionHourlyRepository repository;

    @Value("${petlang.cumulative-from:2025-09-01}")
    private String cumulativeFrom = "2025-09-01";

    public record Amount(BigDecimal value, String unit) {}
    public record Emissions(Amount incinerationWeight, Amount co2Emission,
                            Amount ch4Emission, Amount n2oEmission, Amount totalCo2Equivalent) {}
    public record Response(String machineCode, LocalDate date, LocalDate cumulativeFrom,
                           Emissions today, Emissions cumulative) {}

    @Transactional(readOnly = true)
    public Response get(String machineCode) {
        LocalDate today = HomeYear.today();
        LocalDate from = LocalDate.parse(cumulativeFrom);
        return new Response(machineCode, today, from,
                fromTotals(repository.totalsForMachine(machineCode, today, today)),
                fromTotals(repository.totalsForMachine(machineCode, from, today)));
    }

    private Emissions fromTotals(Map<String, Object> totals) {
        if (((Number) totals.get("records")).longValue() == 0) return null;
        // 가스별 값은 무게로 계산하고, 합계는 DB 저장값(carbon_reduction_tco2eq)을 쓴다.
        var gases = calculate(((Number) totals.get("weight_g")).longValue());
        return new Emissions(gases.incinerationWeight(), gases.co2Emission(), gases.ch4Emission(), gases.n2oEmission(),
                new Amount((BigDecimal)totals.get("carbon_reduction_tco2eq"), "tCO₂eq"));
    }

    /** Workbook sheet 4 L4/M4/N4 and O4; source grams preserved without ROUND (2026-09-22). */
    static Emissions calculate(long weightG) {
        if (weightG < 0) throw new IllegalArgumentException("Negative PET weight");
        BigDecimal tons = BigDecimal.valueOf(weightG, 6);
        BigDecimal co2 = tons.multiply(new BigDecimal("2.748"));
        BigDecimal ch4 = tons.multiply(new BigDecimal("0.0002"));
        BigDecimal n2o = tons.multiply(new BigDecimal("52.1")).movePointLeft(3);
        BigDecimal total = co2.add(ch4.multiply(new BigDecimal("21")).movePointLeft(3))
                .add(n2o.multiply(new BigDecimal("310")).movePointLeft(3));
        return new Emissions(new Amount(tons, "t"), new Amount(co2, "tCO₂"),
                new Amount(ch4, "kgCH₄"), new Amount(n2o, "kgN₂O"), new Amount(total, "tCO₂eq"));
    }
}
