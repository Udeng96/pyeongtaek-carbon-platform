package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.BuildingEnergyIndicatorService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/bems/v1")
public class BuildingEnergyIndicatorController {
    private final BuildingEnergyIndicatorService service;

    @Operation(summary = "평택 표시 대상 건물의 오늘 에너지 지표",
        description = "DB 읽기 전용. complexCodes는 화면 표시 대상 코드 목록(쉼표 구분); 생략 시 등록된 평택시 건물 전체. 타 지역은 제외. 오늘/어제 동일 시간 버킷을 비교하며 부분 누락은 확인된 합계와 PARTIAL, 전체 누락만 null. 단위는 원천 정의 확인 전 미확정.")
    @GetMapping("/energy-indicators")
    public ResponseEntity<ApiResponse<BuildingEnergyIndicatorService.Result>> get(
            @RequestParam String complexCode,
            @RequestParam(required = false) List<String> complexCodes) {
        try {
            return ResponseEntity.ok(ApiResponse.success(service.get(complexCode, complexCodes)));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(ApiResponse.fail(e.getReason()));
        }
    }
}
