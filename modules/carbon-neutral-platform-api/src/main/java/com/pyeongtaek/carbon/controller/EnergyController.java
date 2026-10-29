package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.EnergyIndependenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Energy", description = "에너지 자립률")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class EnergyController {

    private final EnergyIndependenceService energyIndependenceService;

    @Operation(summary = "연도별 에너지 자립률 (year 생략 시 올해, 단위 TJ)")
    @GetMapping("/energy-independence")
    public Map<String, Object> getEnergyIndependence(@org.springframework.web.bind.annotation.RequestParam(required = false) Integer year) {
        return energyIndependenceService.getStats(year);
    }
}
