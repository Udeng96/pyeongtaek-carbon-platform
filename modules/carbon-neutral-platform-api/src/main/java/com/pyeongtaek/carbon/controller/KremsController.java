package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.dto.krems.ResPlant;
import com.pyeongtaek.carbon.enums.KremsType;
import com.pyeongtaek.carbon.enums.Period;
import com.pyeongtaek.carbon.service.KremsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "KREMS", description = "신재생에너지관리시스템 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/krems/v1")
@RequiredArgsConstructor
public class KremsController {

    private final KremsService kremsService;

    @Operation(summary = "발전소 정보 조회")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "인증 필요")
    })
    @GetMapping("/plants")
    public ResponseEntity<ApiResponse<PagedResult<ResPlant>>> getPlants(
            @RequestParam(defaultValue = "0") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {
        return ResponseEntity.ok(ApiResponse.success(kremsService.getPlants(pageNo, pageSize)));
    }

    @Operation(summary = "KREMS 통계 조회",
            description = "period: ho(시간별, searchDate=yyyyMMddHH) / da(일별, searchDate=yyyyMMdd) / mo(월별, searchDate=yyyyMM)\ntype: wind / fc / geo / pv")
    @GetMapping("/stat/{period}/{type}")
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> getStat(
            @Parameter(description = "집계 주기 (ho/da/mo)") @PathVariable String period,
            @Parameter(description = "에너지 유형 (wind/fc/geo/pv)") @PathVariable String type,
            @Parameter(description = "날짜") @RequestParam String searchDate,
            @RequestParam(defaultValue = "0") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {

        if (!Period.CODES.contains(period)) {
            return ResponseEntity.badRequest().body(ApiResponse.fail("지원하지 않는 period입니다. (ho/da/mo)"));
        }
        if (!KremsType.CODES.contains(type)) {
            return ResponseEntity.badRequest().body(ApiResponse.fail("지원하지 않는 type입니다. (wind/fc/geo/pv)"));
        }
        return ResponseEntity.ok(ApiResponse.success(kremsService.getStat(period, type, searchDate, pageNo, pageSize)));
    }
}
