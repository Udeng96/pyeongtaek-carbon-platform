package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.bems.BemsStatMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EnergyIndependenceService {

    /**
     * Wh → TJ. 배출량산정_tool "3. 전기" 의 총발열량 9.6 TJ/GWh 기준이며 발주처 확인값이다.
     * 물리 환산(1 Wh = 3.6E-9 TJ)이 아니라 1차에너지 기준이므로 임의로 3.6 으로 바꾸지 말 것.
     * KREMS 태양광은 Wh, BEMS 6종은 kWh (2026-09-22 사용자 확인).
     */
    private static final BigDecimal WH_TO_TJ = new BigDecimal("9.6E-9");

    private final G1StatQueryService g1Stats;
    private final BemsStatMonthlyRepository bemsStatMonthlyRepo;

    /**
     * 해당 연도 1월 1일 ~ 오늘 기준 에너지 자립률 (2026-09-15 사용자 결정: 진행 중인 달 포함).
     * 생산·소비 모두 월별 저장자료만 조회하며 시간별·일별 자료로 보충하지 않는다.
     * 통계 화면 연간 자립률(/api/stats/g1/independence)과 같은 원본이라 같은 값이 나온다.
     */
    public Map<String, Object> getStats() { return getStats(null); }

    public Map<String, Object> getStats(Integer requestedYear) {
        LocalDate today = HomeYear.today();
        int year = HomeYear.resolve(requestedYear, today);
        LocalDate endDate = HomeYear.endDate(year, today);
        String fromYm = LocalDate.of(year, 1, 1).format(DateTimeFormatter.ofPattern("yyyyMM"));
        String toYm = endDate.format(DateTimeFormatter.ofPattern("yyyyMM"));

        BigDecimal productionWh = g1Stats.krems("mo", "pv", fromYm, toYm).stream()
                .map(r -> (BigDecimal) r.get("pow_gen")).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal productionTj = toTj(productionWh);
        BigDecimal consumptionKwh = bemsStatMonthlyRepo.sumPyeongtaekValByYearMonthRange(fromYm, toYm);
        BigDecimal consumptionTj = toTjFromKwh(consumptionKwh);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", year);
        result.put("production", productionTj);
        result.put("consumption", consumptionTj);
        result.put("rate", calculateRate(productionWh.movePointLeft(3), consumptionKwh));
        return result;
    }

    /**
     * 탄소 배출 화면 "에너지 총 사용량" — 올해 1월 1일 ~ 오늘 BEMS 소비량과 전년 같은 기간 대비 증감률.
     * 자립률의 소비량과 같은 원본·같은 환산이라 두 값이 어긋나지 않는다.
     */
    public Map<String, Object> getConsumption(Integer requestedYear) {
        LocalDate today = HomeYear.today();
        int year = HomeYear.resolve(requestedYear, today);
        LocalDate endDate = HomeYear.endDate(year, today);
        var format = DateTimeFormatter.ofPattern("yyyyMM");

        BigDecimal now = toTjFromKwh(bemsStatMonthlyRepo.sumPyeongtaekValByYearMonthRange(
                LocalDate.of(year, 1, 1).format(format), endDate.format(format)));
        BigDecimal before = toTjFromKwh(bemsStatMonthlyRepo.sumPyeongtaekValByYearMonthRange(
                LocalDate.of(year - 1, 1, 1).format(format), endDate.minusYears(1).format(format)));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", year);
        result.put("unit", "TJ");
        result.put("total", now);
        result.put("previousTotal", before);
        result.put("changeRate", before.signum() == 0 ? null
                : now.subtract(before).multiply(BigDecimal.valueOf(100))
                        .divide(before, 1, RoundingMode.HALF_UP));
        return result;
    }

    /** BEMS 6종은 kWh. 9.6 TJ/GWh 기준(= 9.6E-6 TJ/kWh) */
    private BigDecimal toTjFromKwh(BigDecimal kwh) {
        if (kwh == null) return BigDecimal.ZERO;
        return kwh.multiply(new BigDecimal("9.6E-6")).setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal toTj(BigDecimal wh) {
        if (wh == null) return BigDecimal.ZERO;
        return wh.multiply(WH_TO_TJ).setScale(3, RoundingMode.HALF_UP);
    }

    /** 소비량이 0이면 비율을 낼 수 없으므로 null */
    static BigDecimal calculateRate(BigDecimal production, BigDecimal consumption) {
        if (consumption == null || consumption.signum() == 0) return null;
        BigDecimal value = production.multiply(BigDecimal.valueOf(100))
                .divide(consumption, 8, RoundingMode.HALF_UP);
        return value.setScale(value.signum() != 0 && value.abs().compareTo(new BigDecimal("0.01")) < 0 ? 6 : 2, RoundingMode.HALF_UP);
    }
}
