package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
public class HomeSummaryResponse {

    private BigDecimal latestEmissionTotal;
    private Short      latestEmissionYear;
    /** 수목 NPP + 토양 탄소저장량 합산 (tCO₂) */
    private BigDecimal latestAbsorptionTotal;
    private Short latestAbsorptionYear;
    private Short previousAbsorptionYear;
    private BigDecimal previousAbsorptionTotal;
    /** DB에 기록된 연도 기준 전년 대비 증감률(%), 소수점 한 자리. */
    private BigDecimal absorptionYoyChange;
    /** 수목 NPP만 (tCO₂) — 홈 막대차트 자연흡수 기본값 */
    private BigDecimal treeAbsorptionTco2;
    /** 토양 탄소저장량 (tCO₂) — 홈 막대차트 자연흡수에 합산 */
    private BigDecimal soilAbsorptionTco2;
}