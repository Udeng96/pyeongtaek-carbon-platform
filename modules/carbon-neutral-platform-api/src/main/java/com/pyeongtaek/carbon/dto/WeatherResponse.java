package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class WeatherResponse {
    /** 기온 (°C) */
    private String tmp;
    /** 하늘상태 코드 (1:맑음, 3:구름많음, 4:흐림) */
    private String sky;
    /** 강수형태 코드 (0:없음, 1:비, 2:비/눈, 3:눈, 4:소나기) */
    private String pty;
    /** PM10 미세먼지 농도 (㎍/㎥) */
    private String pm10;
    /** PM2.5 초미세먼지 농도 (㎍/㎥) */
    private String pm25;
}