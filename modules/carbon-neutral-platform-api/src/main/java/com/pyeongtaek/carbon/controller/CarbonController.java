package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.AbsorptionStatsResponse;
import com.pyeongtaek.carbon.dto.EmissionStatsResponse;
import com.pyeongtaek.carbon.dto.HomeAbsorptionLandResponse;
import com.pyeongtaek.carbon.dto.HomeEmissionTrendResponse;
import com.pyeongtaek.carbon.dto.HomeSigunScoresResponse;
import com.pyeongtaek.carbon.dto.HomeSummaryResponse;
import com.pyeongtaek.carbon.dto.StdgAbsorptionResponse;
import com.pyeongtaek.carbon.dto.StdgEmissionResponse;
import com.pyeongtaek.carbon.service.CarbonStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/carbon")
@RequiredArgsConstructor
public class CarbonController {

    private final CarbonStatsService carbonStatsService;

    /** 홈 요약 KPI (배출·흡수 총량) */
    @GetMapping("/home/summary")
    public ResponseEntity<HomeSummaryResponse> getHomeSummary() {
        return ResponseEntity.ok(carbonStatsService.getHomeSummary());
    }

    /** 홈 연도별 배출 추세 (라인차트) */
    @GetMapping("/home/emission-trend")
    public ResponseEntity<HomeEmissionTrendResponse> getHomeEmissionTrend() {
        return ResponseEntity.ok(carbonStatsService.getHomeEmissionTrend());
    }

    /** 홈 토지유형별 탄소 흡수량 */
    @GetMapping("/home/absorption-land")
    public ResponseEntity<HomeAbsorptionLandResponse> getHomeAbsorptionLand() {
        return ResponseEntity.ok(carbonStatsService.getHomeAbsorptionLand());
    }

    /** 홈 경기도 시·군별 탄소 흡수량 비교 */
    @GetMapping("/home/sigun-scores")
    public ResponseEntity<HomeSigunScoresResponse> getHomeSigunScores() {
        return ResponseEntity.ok(carbonStatsService.getHomeSigunScores());
    }

    /** 홈 경기도 시·군별 탄소 배출량 비교 */
    @GetMapping("/home/sigun-emission")
    public ResponseEntity<Map<String, Object>> getSigunEmissionComparison() {
        return ResponseEntity.ok(carbonStatsService.getSigunEmissionComparison());
    }

    /** 데이터 수집 기간 (MIN/MAX year) */
    @GetMapping("/data-period")
    public ResponseEntity<Map<String, Object>> getDataPeriod() {
        return ResponseEntity.ok(carbonStatsService.getDataPeriod());
    }

    /** 탄소 배출 탭 통계 (에너지원별) */
    @GetMapping("/emissions")
    public ResponseEntity<EmissionStatsResponse> getEmissionStats() {
        return ResponseEntity.ok(carbonStatsService.getEmissionStats());
    }

    /** 읍면동별 탄소 배출량 (지역별 비교 차트) */
    @GetMapping("/emission/regional")
    public ResponseEntity<StdgEmissionResponse> getRegionalEmission(
            @RequestParam(required = false) Short year) {
        return ResponseEntity.ok(carbonStatsService.getRegionalEmission(year));
    }

    /** 읍면동별 탄소 배출량 연도 범위 합산 */
    @GetMapping("/emission/regional/range")
    public ResponseEntity<StdgEmissionResponse> getRegionalEmissionRange(
            @RequestParam(required = false) Short startYear,
            @RequestParam(required = false) Short endYear) {
        return ResponseEntity.ok(carbonStatsService.getRegionalEmissionRange(startYear, endYear));
    }

    /** 탄소 흡수 탭 통계 */
    @GetMapping("/absorption")
    public ResponseEntity<AbsorptionStatsResponse> getAbsorptionStats() {
        return ResponseEntity.ok(carbonStatsService.getAbsorptionStats());
    }

    /** 연도별 탄소 흡수량 추세 (통계 라인차트) */
    @GetMapping("/absorption/trend")
    public ResponseEntity<HomeEmissionTrendResponse> getAbsorptionYearlyTrend() {
        return ResponseEntity.ok(carbonStatsService.getAbsorptionYearlyTrend());
    }

    /** 읍면동별 탄소 흡수량 (지역별 비교 차트) */
    @GetMapping("/absorption/regional")
    public ResponseEntity<StdgAbsorptionResponse> getRegionalAbsorption(
            @RequestParam(required = false) Short year) {
        return ResponseEntity.ok(carbonStatsService.getRegionalAbsorption(year));
    }
}