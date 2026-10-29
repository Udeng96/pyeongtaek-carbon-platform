package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class HomeStatsResponse {

    private BigDecimal latestEmissionTotal;
    private Short      latestEmissionYear;
    private BigDecimal latestAbsorptionTotal;

    private List<EmissionTrend>    emissionTrend;
    private List<AbsorptionByLand> absorptionByLand;

    @Getter @Builder
    public static class EmissionTrend {
        private Short      year;
        private BigDecimal annual;
    }

    @Getter @Builder
    public static class AbsorptionByLand {
        private String     landType;
        private BigDecimal totalNpp;
        private BigDecimal areaSqm;
    }
}