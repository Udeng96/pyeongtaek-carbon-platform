package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.AbsorptionStatsResponse;
import com.pyeongtaek.carbon.dto.EmissionStatsResponse;
import com.pyeongtaek.carbon.dto.HomeAbsorptionLandResponse;
import com.pyeongtaek.carbon.dto.HomeEmissionTrendResponse;
import com.pyeongtaek.carbon.dto.HomeSigunScoresResponse;
import com.pyeongtaek.carbon.dto.HomeStatsResponse;
import com.pyeongtaek.carbon.dto.HomeSummaryResponse;
import com.pyeongtaek.carbon.dto.StdgAbsorptionResponse;
import com.pyeongtaek.carbon.dto.StdgEmissionResponse;
import com.pyeongtaek.carbon.entity.StdgCarbonEmission;
import com.pyeongtaek.carbon.entity.StdgSigunEmission;
import com.pyeongtaek.carbon.repository.StdgCarbonEmissionRepository;
import com.pyeongtaek.carbon.repository.StdgSigunAbsorptionRepository;
import com.pyeongtaek.carbon.repository.StdgSigunEmissionRepository;
import com.pyeongtaek.carbon.repository.StdgSoilCarbonRepository;
import com.pyeongtaek.carbon.repository.StdgTreeAbsorptionRepository;
import com.pyeongtaek.carbon.repository.StdgTreeAbsorptionTotalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CarbonStatsService {

    private static final short LATEST_YEAR = 2024;

    private final StdgCarbonEmissionRepository      stdgRepo;
    private final StdgTreeAbsorptionRepository      treeRepo;
    private final StdgTreeAbsorptionTotalRepository treeTotalRepo;
    private final StdgSoilCarbonRepository          soilStdgRepo;
    private final StdgSigunAbsorptionRepository sigunAbsorptionRepo;
    private final StdgSigunEmissionRepository   sigunEmissionRepo;

    @Transactional(readOnly = true)
    public HomeStatsResponse getHomeStats() {
        List<Object[]> emissionRows = stdgRepo.sumTotalByAllYears();
        Short latestEmissionYear = stdgRepo.findMaxYear();
        if (latestEmissionYear == null) latestEmissionYear = LATEST_YEAR;
        BigDecimal latestEmissionTotal = orZero(stdgRepo.sumTotalByYear(latestEmissionYear));

        Short absorptionYear = treeRepo.findMaxYear();
        if (absorptionYear == null) absorptionYear = LATEST_YEAR;
        BigDecimal totalAbsorption = orZero(treeRepo.sumTotalNppByYear(absorptionYear));
        List<Object[]> absorptionRows = treeRepo.sumNppByLandType(absorptionYear);

        return HomeStatsResponse.builder()
                .latestEmissionTotal(latestEmissionTotal)
                .latestEmissionYear(latestEmissionYear)
                .latestAbsorptionTotal(totalAbsorption)
                .emissionTrend(emissionRows.stream()
                        .map(r -> HomeStatsResponse.EmissionTrend.builder()
                                .year((Short) r[0])
                                .annual((BigDecimal) r[1])
                                .build())
                        .toList())
                .absorptionByLand(absorptionRows.stream()
                        .map(r -> HomeStatsResponse.AbsorptionByLand.builder()
                                .landType((String) r[0])
                                .totalNpp((BigDecimal) r[1])
                                .areaSqm((BigDecimal) r[2])
                                .build())
                        .toList())
                .build();
    }

    // ── 홈 분리 API ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public HomeSummaryResponse getHomeSummary() {
        Short emissionYear = stdgRepo.findMaxYear();
        if (emissionYear == null) emissionYear = LATEST_YEAR;
        BigDecimal totalEmission = orZero(stdgRepo.sumTotalByYear(emissionYear));

        // Use the same detail year/data as the home land breakdown.
        Short treeYear = treeRepo.findMaxYear();
        BigDecimal treeTotal = treeYear == null ? null : treeRepo.sumTotalNppByYear(treeYear);
        Short previousYear = treeYear == null ? null : (short) (treeYear - 1);
        BigDecimal previousTotal = previousYear == null ? null : treeRepo.sumTotalNppByYear(previousYear);
        if (previousYear != null && previousTotal == null) {
            previousTotal = treeTotalRepo.sumTotalNppByYear(previousYear);
        }
        // 토양 저장량은 단위(tC/tCO2) 확인 전까지 합치지 않는다 — 기존 화면 유지 (2026-09-23).
        // Compare DB year labels as requested; missing/zero prior values are not a 0% change.
        BigDecimal change = treeTotal == null || previousTotal == null || previousTotal.signum() <= 0
                ? null : treeTotal.subtract(previousTotal).multiply(BigDecimal.valueOf(100))
                .divide(previousTotal, 1, java.math.RoundingMode.HALF_UP);

        return HomeSummaryResponse.builder()
                .latestEmissionTotal(totalEmission)
                .latestEmissionYear(emissionYear)
                .latestAbsorptionTotal(treeTotal)
                .latestAbsorptionYear(treeYear)
                .previousAbsorptionYear(previousYear)
                .previousAbsorptionTotal(previousTotal)
                .absorptionYoyChange(change)
                .treeAbsorptionTco2(treeTotal)
                .soilAbsorptionTco2(BigDecimal.ZERO)
                .build();
    }

    @Transactional(readOnly = true)
    public HomeEmissionTrendResponse getHomeEmissionTrend() {
        List<Object[]> rows = stdgRepo.sumTotalByAllYears();
        return HomeEmissionTrendResponse.builder()
                .items(rows.stream()
                        .map(r -> HomeEmissionTrendResponse.TrendItem.builder()
                                .year((Short) r[0])
                                .annual((BigDecimal) r[1])
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public HomeAbsorptionLandResponse getHomeAbsorptionLand() {
        Short absorptionYear = treeRepo.findMaxYear();
        if (absorptionYear == null) absorptionYear = LATEST_YEAR;

        List<Object[]> rows = treeRepo.sumNppByLandType(absorptionYear);

        return HomeAbsorptionLandResponse.builder()
                .year(absorptionYear)
                .items(rows.stream()
                        .map(r -> HomeAbsorptionLandResponse.LandItem.builder()
                                .landType((String) r[0])
                                .totalNpp((BigDecimal) r[1])
                                .areaSqm((BigDecimal) r[2])
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public HomeSigunScoresResponse getHomeSigunScores() {
        return HomeSigunScoresResponse.builder()
                .items(sigunAbsorptionRepo.findAll().stream()
                        .map(s -> HomeSigunScoresResponse.SigunItem.builder()
                                .sigunNm(s.getSigunNm())
                                .totalAbsorption(s.getTotal())
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSigunEmissionComparison() {
        Short year = sigunEmissionRepo.findMaxYear();
        if (year == null) return Map.of("items", List.of());

        List<StdgSigunEmission> list = sigunEmissionRepo.findByStatYear(year);
        List<Map<String, Object>> items = list.stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("sigunNm", e.getSigunNm());
                    m.put("emission", e.getTotal());
                    return m;
                })
                .toList();
        return Map.of("items", items);
    }

    // ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AbsorptionStatsResponse getAbsorptionStats() {
        Short treeTotalYear = treeTotalRepo.findMaxYear();
        if (treeTotalYear == null) treeTotalYear = LATEST_YEAR;

        Short treeYear = treeRepo.findMaxYear();
        if (treeYear == null) treeYear = LATEST_YEAR;

        Short soilYear = soilStdgRepo.findMaxYear();
        if (soilYear == null) soilYear = LATEST_YEAR;

        BigDecimal detailTotal = treeRepo.sumTotalNppByYear(treeYear);
        BigDecimal biotopTotal = detailTotal != null && treeYear >= treeTotalYear
                ? detailTotal : orZero(treeTotalRepo.sumTotalNppByYear(treeTotalYear));
        BigDecimal forestNpp   = orZero(treeRepo.sumForestNppByYear(treeYear));
        BigDecimal forestArea  = orZero(treeRepo.sumForestAreaByYear(treeYear));
        BigDecimal soilTotal   = orZero(soilStdgRepo.sumTotalStorageByYear(soilYear));
        BigDecimal soilArea    = orZero(soilStdgRepo.sumTotalAreaByYear(soilYear));

        List<Object[]> treeByLand = treeRepo.sumNppByLandType(treeYear);
        List<Object[]> soilByLand = soilStdgRepo.sumSoilByLandType(soilYear);

        return AbsorptionStatsResponse.builder()
                .biotopTotalNpp(biotopTotal)
                .forestNpp(forestNpp)
                .forestAreaSqm(forestArea)
                .soilTotalStorageTc(soilTotal)
                .soilTotalAreaSqm(soilArea)
                .absorptionByLand(treeByLand.stream()
                        .map(r -> AbsorptionStatsResponse.LandItem.builder()
                                .landType((String) r[0])
                                .value((BigDecimal) r[1])
                                .areaSqm((BigDecimal) r[2])
                                .build())
                        .toList())
                .soilByLand(soilByLand.stream()
                        .map(r -> AbsorptionStatsResponse.LandItem.builder()
                                .landType((String) r[0])
                                .value((BigDecimal) r[1])
                                .areaSqm((BigDecimal) r[2])
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public EmissionStatsResponse getEmissionStats() {
        Short year = stdgRepo.findMaxYear();
        if (year == null) {
            return EmissionStatsResponse.builder()
                    .year((short) 0)
                    .totalEmission(BigDecimal.ZERO)
                    .bySource(List.of())
                    .build();
        }

        BigDecimal total = orZero(stdgRepo.sumTotalByYear(year));
        BigDecimal elec  = orZero(stdgRepo.sumElecByYear(year));
        BigDecimal trsp  = orZero(stdgRepo.sumTrspByYear(year));
        BigDecimal hetng = orZero(stdgRepo.sumHetngByYear(year));

        return EmissionStatsResponse.builder()
                .year(year)
                .totalEmission(total)
                .bySource(List.of(
                        EmissionStatsResponse.SourceItem.builder().sourceType("ELEC").annualTotal(elec).build(),
                        EmissionStatsResponse.SourceItem.builder().sourceType("TRANSPORT").annualTotal(trsp).build(),
                        EmissionStatsResponse.SourceItem.builder().sourceType("HEATING").annualTotal(hetng).build()
                ))
                .build();
    }

    @Transactional(readOnly = true)
    public StdgAbsorptionResponse getRegionalAbsorption(Short year) {
        Short treeYear = year;
        if (treeYear == null) {
            Short detailYear = treeRepo.findMaxYear();
            Short totalYear = treeTotalRepo.findMaxYear();
            treeYear = detailYear == null ? totalYear : totalYear == null ? detailYear
                    : (short) Math.max(detailYear, totalYear);
        }
        if (treeYear == null) treeYear = LATEST_YEAR;

        Short forestYear = (year != null) ? year : treeRepo.findMaxYear();
        if (forestYear == null) forestYear = LATEST_YEAR;

        Short soilYear = (year != null) ? year : soilStdgRepo.findMaxYear();
        if (soilYear == null) soilYear = LATEST_YEAR;

        // 수목은 연도마다 자료가 다른 테이블에 있다 — 상세(읍면동x토지유형)가 있으면 그것을,
        // 없으면 요약 테이블을 쓴다. 해당 연도에 둘 다 없으면 빈 목록(화면 0)이 된다.
        List<Object[]> treeRows = treeRepo.sumNppByStdg(treeYear);
        if (treeRows.isEmpty()) treeRows = treeTotalRepo.sumNppByStdg(treeYear);
        List<Object[]> forestRows = treeRepo.sumForestNppByStdg(forestYear);
        List<Object[]> soilRows   = soilStdgRepo.sumSoilByStdg(soilYear);

        return StdgAbsorptionResponse.builder()
                .year(treeYear)
                .treeItems(treeRows.stream()
                        .map(r -> StdgAbsorptionResponse.Item.builder()
                                .stdgNm((String) r[0])
                                .value(r[1] != null ? new BigDecimal(r[1].toString()) : BigDecimal.ZERO)
                                .build())
                        .toList())
                .forestItems(forestRows.stream()
                        .map(r -> StdgAbsorptionResponse.Item.builder()
                                .stdgNm((String) r[0])
                                .value((BigDecimal) r[1])
                                .build())
                        .toList())
                .soilItems(soilRows.stream()
                        .map(r -> StdgAbsorptionResponse.Item.builder()
                                .stdgNm((String) r[0])
                                .value((BigDecimal) r[1])
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public StdgEmissionResponse getRegionalEmission(Short year) {
        Short targetYear = (year != null) ? year : stdgRepo.findMaxYear();
        if (targetYear == null) targetYear = LATEST_YEAR;

        List<StdgCarbonEmission> list = stdgRepo.findByCmpttnYrOrderBySumEhqtyDesc(targetYear);

        return StdgEmissionResponse.builder()
                .year(targetYear)
                .items(list.stream()
                        .map(e -> StdgEmissionResponse.Item.builder()
                                .stdgCd(e.getStdgCd())
                                .stdgNm(e.getStdgNm())
                                .elpwr(e.getBldgElpwrUseCbnEhqty())
                                .gas(e.getBldgGasUseCbnEhqty())
                                .hetng(e.getBldgHetngUseCbnEhqty())
                                .trsp(e.getTrspLv6CbnEhqty())
                                .sum(e.getSumEhqty())
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public StdgEmissionResponse getRegionalEmissionRange(Short startYear, Short endYear) {
        Short maxYear = stdgRepo.findMaxYear();
        if (maxYear == null) maxYear = LATEST_YEAR;
        if (startYear == null) startYear = maxYear;
        if (endYear == null) endYear = maxYear;

        List<Object[]> rows = stdgRepo.sumByStdgBetweenYears(startYear, endYear);

        return StdgEmissionResponse.builder()
                .year(endYear)
                .items(rows.stream()
                        .map(r -> StdgEmissionResponse.Item.builder()
                                .stdgCd((String) r[0])
                                .stdgNm((String) r[1])
                                .elpwr((BigDecimal) r[2])
                                .gas((BigDecimal) r[3])
                                .hetng((BigDecimal) r[4])
                                .trsp((BigDecimal) r[5])
                                .sum((BigDecimal) r[6])
                                .build())
                        .toList())
                .build();
    }

    private static BigDecimal orZero(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    @Transactional(readOnly = true)
    public HomeEmissionTrendResponse getAbsorptionYearlyTrend() {
        // 원본은 kg 단위다. 수목·토양 모두 1,000 으로 나눠 t 으로 맞춘다 (2026-09-27).
        Map<Short, BigDecimal> treeByYear = new java.util.HashMap<>();
        for (Object[] r : treeTotalRepo.sumTotalNppByAllYears()) {
            Short yr = ((Number) r[0]).shortValue();
            BigDecimal val = r[1] != null ? new BigDecimal(r[1].toString()) : BigDecimal.ZERO;
            treeByYear.put(yr, val.divide(java.math.BigDecimal.valueOf(1000), 4, java.math.RoundingMode.HALF_UP));
        }

        Map<Short, BigDecimal> soilByYear = new java.util.HashMap<>();
        for (Object[] r : soilStdgRepo.sumTotalStorageByAllYears()) {
            Short yr = ((Number) r[0]).shortValue();
            BigDecimal val = r[1] != null ? new BigDecimal(r[1].toString()) : BigDecimal.ZERO;
            soilByYear.put(yr, val.divide(java.math.BigDecimal.valueOf(1000), 4, java.math.RoundingMode.HALF_UP));
        }

        java.util.Set<Short> allYears = new java.util.TreeSet<>();
        allYears.addAll(treeByYear.keySet());
        allYears.addAll(soilByYear.keySet());

        return HomeEmissionTrendResponse.builder()
                .items(allYears.stream()
                        .map(yr -> HomeEmissionTrendResponse.TrendItem.builder()
                                .year(yr)
                                .annual(treeByYear.getOrDefault(yr, BigDecimal.ZERO)
                                        .add(soilByYear.getOrDefault(yr, BigDecimal.ZERO)))
                                .build())
                        .toList())
                .build();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDataPeriod() {
        Short minYear = stdgRepo.findMinYear();
        Short maxYear = stdgRepo.findMaxYear();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("startYear", minYear);
        result.put("endYear", maxYear);
        return result;
    }
}