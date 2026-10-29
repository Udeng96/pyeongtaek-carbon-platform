package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class AbsorptionStatsResponse {

    /** 비오톱 기반 총 탄소흡수량 (kgC/yr) → 프론트에서 단위변환 */
    private BigDecimal biotopTotalNpp;

    /** 산림 흡수량 (kgC/yr) — 자연산림 + 식재산림 */
    private BigDecimal forestNpp;

    /** 토양 탄소저장량 합계 (tC) */
    private BigDecimal soilTotalStorageTc;

    /** 토양 면적 합계 (㎡) */
    private BigDecimal soilTotalAreaSqm;

    /** 산림(자연산림+식재산림) 면적 합계 (㎡) */
    private BigDecimal forestAreaSqm;

    /** 토지유형별 비오톱 흡수량 */
    private List<LandItem> absorptionByLand;

    /** 토지유형별 토양 저장량 */
    private List<LandItem> soilByLand;

    @Getter
    @Builder
    public static class LandItem {
        private String     landType;
        private BigDecimal value;
        private BigDecimal areaSqm;
    }
}