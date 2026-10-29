package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.SolarEnergyIndicatorService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/krems/v1")
public class SolarEnergyIndicatorController {
    private final SolarEnergyIndicatorService service;

    @Operation(summary = "태양광 발전소 에너지 생산 지표", description = "저장된 시간별 pow_gen(Wh)을 합산하여 kWh 반환. basis=today(오늘)/latest(선택 발전소 최신 수신일). 전일 같은 시간대와 표시 대상 발전소 전체를 비교. DB 읽기 전용.")
    @GetMapping("/energy-indicators")
    public ResponseEntity<ApiResponse<SolarEnergyIndicatorService.Result>> get(
            @RequestParam int plantSeq, @RequestParam List<Integer> plantSeqs,
            @RequestParam(defaultValue = "today") String basis) {
        try {
            return ResponseEntity.ok(ApiResponse.success(service.get(plantSeq, plantSeqs, basis)));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(ApiResponse.fail(e.getReason()));
        }
    }
}
