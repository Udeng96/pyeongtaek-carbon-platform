package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.WeatherResponse;
import com.pyeongtaek.carbon.service.WeatherService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weather")
@RequiredArgsConstructor
public class WeatherController {

    private final WeatherService weatherService;

    @GetMapping("/current")
    public ResponseEntity<WeatherResponse> getCurrentWeather() {
        WeatherResponse weather = weatherService.getCurrentWeather();
        if (weather == null) {
            return ResponseEntity.status(503).build();
        }
        return ResponseEntity.ok(weather);
    }
}