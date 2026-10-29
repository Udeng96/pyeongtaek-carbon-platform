package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.bems.ResComplex;
import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.enums.BemsType;
import com.pyeongtaek.carbon.enums.Period;
import com.pyeongtaek.carbon.service.BemsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "BEMS", description = "건물에너지관리시스템 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/bems/v1")
@RequiredArgsConstructor
public class BemsController {

    private final BemsService bemsService;

    @Operation(summary = "건물정보 조회")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "인증 필요")
    })
    @GetMapping("/complex")
    public ResponseEntity<ApiResponse<PagedResult<ResComplex>>> getComplex(
            @RequestParam(defaultValue = "0") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {
        return ResponseEntity.ok(ApiResponse.success(bemsService.getComplex(pageNo, pageSize)));
    }

    @Operation(summary = "전기요금 조회")
    @GetMapping("/electric_price")
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> getElectricPrice(
            @Parameter(description = "날짜 (yyyyMMdd)") @RequestParam String searchDate,
            @RequestParam(defaultValue = "0") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {
        return ResponseEntity.ok(ApiResponse.success(bemsService.getElectricPrice(searchDate, pageNo, pageSize)));
    }

    @Operation(summary = "BEMS 통계 조회",
            description = "period: ho(시간별) / da(일별) / mo(월별)\ntype: heating / elechot / cold / water / gas / electric")
    @GetMapping("/stat/{period}/{type}")
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> getStat(
            @Parameter(description = "집계 주기 (ho/da/mo)") @PathVariable String period,
            @Parameter(description = "에너지 유형") @PathVariable String type,
            @Parameter(description = "날짜 (ho·da: yyyyMMdd, mo: yyyyMM)") @RequestParam String searchDate,
            @RequestParam(defaultValue = "0") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {

        if (!Period.CODES.contains(period)) {
            return ResponseEntity.badRequest().body(ApiResponse.fail("지원하지 않는 period입니다. (ho/da/mo)"));
        }
        if (!BemsType.CODES.contains(type)) {
            return ResponseEntity.badRequest().body(ApiResponse.fail("지원하지 않는 type입니다. (heating/elechot/cold/water/gas/electric)"));
        }
        return ResponseEntity.ok(ApiResponse.success(bemsService.getStat(period, type, searchDate, pageNo, pageSize)));
    }
}
