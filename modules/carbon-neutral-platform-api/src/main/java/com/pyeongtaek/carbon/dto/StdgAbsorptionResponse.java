package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class StdgAbsorptionResponse {

    private Short      year;
    private List<Item> treeItems;    // 수목 흡수량 (읍면동별 전체 합산)
    private List<Item> forestItems;  // 산림(자연산림+식재산림) 흡수량 (읍면동별)
    private List<Item> soilItems;    // 토양 저장량 (읍면동별 합산)

    @Getter
    @Builder
    public static class Item {
        private String     stdgNm;  // 읍면동명
        private BigDecimal value;   // 합산값
    }
}