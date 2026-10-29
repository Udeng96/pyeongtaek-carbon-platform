package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class HomeSigunScoresResponse {

    private List<SigunItem> items;

    @Getter
    @Builder
    public static class SigunItem {
        private String sigunNm;
        private Long   totalAbsorption;
    }
}