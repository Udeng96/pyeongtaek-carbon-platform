package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class HomeAbsorptionLandResponse {

    private Short      year;
    private List<LandItem> items;

    @Getter
    @Builder
    public static class LandItem {
        private String     landType;
        private BigDecimal totalNpp;
        private BigDecimal areaSqm;
    }
}