package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class HomeEmissionTrendResponse {

    private List<TrendItem> items;

    @Getter
    @Builder
    public static class TrendItem {
        private Short      year;
        private BigDecimal annual;
    }
}