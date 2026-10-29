package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.WeatherResponse;
import com.pyeongtaek.carbon.entity.AirQuality;
import com.pyeongtaek.carbon.entity.UltraSrtFcst;
import com.pyeongtaek.carbon.repository.AirQualityRepository;
import com.pyeongtaek.carbon.repository.UltraSrtFcstRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherService {

    private static final int PYEONGTAEK_NX = 61;
    private static final int PYEONGTAEK_NY = 115;
    private static final String PYEONGTAEK_STATION = "비전동";

    private final UltraSrtFcstRepository ultraSrtFcstRepository;
    private final AirQualityRepository airQualityRepository;

    public WeatherResponse getCurrentWeather() {
        List<UltraSrtFcst> fcstList = ultraSrtFcstRepository
                .findLatest(PYEONGTAEK_NX, PYEONGTAEK_NY, PageRequest.of(0, 1));
        UltraSrtFcst fcst = fcstList.isEmpty() ? null : fcstList.get(0);

        List<AirQuality> airList = airQualityRepository
                .findLatest(PYEONGTAEK_STATION, PageRequest.of(0, 1));
        AirQuality air = airList.isEmpty() ? null : airList.get(0);

        if (fcst == null && air == null) return null;

        return WeatherResponse.builder()
                .tmp(fcst != null ? fcst.getT1h() : null)
                .sky(fcst != null ? fcst.getSky() : null)
                .pty(fcst != null ? fcst.getPty() : null)
                .pm10(air != null ? air.getPm10Value() : null)
                .pm25(air != null ? air.getPm25Value() : null)
                .build();
    }
}