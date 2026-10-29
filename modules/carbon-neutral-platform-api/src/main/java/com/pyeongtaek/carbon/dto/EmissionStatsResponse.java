package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class EmissionStatsResponse {

    private Short      year;
    private BigDecimal totalEmission;
    private List<SourceItem> bySource;

    @Getter
    @Builder
    public static class SourceItem {
        /** GAS / ELEC / HEATING */
        private String     sourceType;
        private BigDecimal annualTotal;
    }
}