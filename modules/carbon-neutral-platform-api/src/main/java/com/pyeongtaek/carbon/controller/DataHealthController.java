package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.DataHealthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "DataHealth", description = "데이터 건강도")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class DataHealthController {

    private final DataHealthService dataHealthService;

    @Operation(summary = "데이터 건강도 (정상/오류/미수신)",
               description = "평택 BEMS 건물 · 평택 태양광 · PET 수거기와 운영 G3 IoT를 집계한다. 현재 시점만 판정한다. 미수신 = 값이 저장되지 않음, 오류 = 저장은 됐는데 값이 이상함.")
    @GetMapping("/data-health")
    public Map<String, Object> getDataHealth(@org.springframework.web.bind.annotation.RequestParam(required = false) Integer year) {
        return dataHealthService.getStats(year);
    }
}
