package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class StdgEmissionResponse {

    private Short        year;
    private List<Item>   items;

    @Getter
    @Builder
    public static class Item {
        private String     stdgCd;
        private String     stdgNm;
        private BigDecimal elpwr;   // 전기
        private BigDecimal gas;     // 가스
        private BigDecimal hetng;   // 난방
        private BigDecimal trsp;    // 교통
        private BigDecimal sum;     // 합계
    }
}