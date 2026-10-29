package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.G1BuildingSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "G1Building Sync", description = "BEMS/KREMS 데이터 수동 동기화")
@RestController
@RequestMapping("/api/g1building/sync")
@RequiredArgsConstructor
public class G1BuildingSyncController {

    private final G1BuildingSyncService syncService;

    @Operation(summary = "전체 동기화", description = "BEMS/KREMS 전체 데이터 수동 동기화")
    @PostMapping
    public ResponseEntity<ApiResponse<String>> syncAll() {
        syncService.syncAll();
        return ResponseEntity.ok(ApiResponse.success("동기화 완료"));
    }

    @Operation(summary = "초기 일괄 동기화 (BEMS + KREMS)", description = "2026-01-01 ~ 오늘까지 전체 동기화 (시간 소요 큼)")
    @PostMapping("/initial")
    public ResponseEntity<ApiResponse<String>> syncInitialRange() {
        syncService.syncInitialRange();
        return ResponseEntity.ok(ApiResponse.success("초기 일괄 동기화 완료"));
    }

    @Operation(summary = "BEMS 초기 일괄 동기화", description = "2026-01-01 ~ 오늘까지 BEMS stat 테이블 전체 동기화")
    @PostMapping("/initial/bems")
    public ResponseEntity<ApiResponse<String>> syncBemsInitialRange() {
        syncService.syncBemsInitialRange();
        return ResponseEntity.ok(ApiResponse.success("BEMS 초기 일괄 동기화 완료"));
    }

    @Operation(summary = "KREMS 초기 일괄 동기화", description = "2026-01-01 ~ 오늘까지 KREMS stat 테이블 전체 동기화")
    @PostMapping("/initial/krems")
    public ResponseEntity<ApiResponse<String>> syncKremsInitialRange() {
        syncService.syncKremsInitialRange();
        return ResponseEntity.ok(ApiResponse.success("KREMS 초기 일괄 동기화 완료"));
    }

    @Operation(summary = "건물 정보 동기화")
    @PostMapping("/bems/complex")
    public ResponseEntity<ApiResponse<String>> syncBemsComplex() {
        syncService.syncBemsComplex();
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "전기요금 동기화")
    @PostMapping("/bems/electric-price")
    public ResponseEntity<ApiResponse<String>> syncBemsElectricPrice(
            @RequestParam String searchDate) {
        syncService.syncBemsElectricPrice(searchDate);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "BEMS 시간별 통계 동기화")
    @PostMapping("/bems/stat/hourly")
    public ResponseEntity<ApiResponse<String>> syncBemsStatHourly(
            @RequestParam String valDate,
            @RequestParam String statType) {
        syncService.syncBemsStatHourly(valDate, statType);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "BEMS 일별 통계 동기화")
    @PostMapping("/bems/stat/daily")
    public ResponseEntity<ApiResponse<String>> syncBemsStatDaily(
            @RequestParam String valDate,
            @RequestParam String statType) {
        syncService.syncBemsStatDaily(valDate, statType);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "BEMS 월별 통계 동기화")
    @PostMapping("/bems/stat/monthly")
    public ResponseEntity<ApiResponse<String>> syncBemsStatMonthly(
            @RequestParam String valDate,
            @RequestParam String statType) {
        syncService.syncBemsStatMonthly(valDate, statType);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "발전소 정보 동기화")
    @PostMapping("/krems/plant")
    public ResponseEntity<ApiResponse<String>> syncKremsPlant() {
        syncService.syncKremsPlant();
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "KREMS 시간별 통계 동기화", description = "searchDate: yyyyMMdd 형식 (예: 20260811) — 해당 날의 시간별 데이터 전체 동기화")
    @PostMapping("/krems/stat/hourly")
    public ResponseEntity<ApiResponse<String>> syncKremsStatHourly(
            @RequestParam String searchDate) {
        syncService.syncKremsStatHourly(searchDate);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "KREMS 일별 통계 동기화")
    @PostMapping("/krems/stat/daily")
    public ResponseEntity<ApiResponse<String>> syncKremsStatDaily(
            @RequestParam String searchDate) {
        syncService.syncKremsStatDaily(searchDate);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "KREMS 월별 통계 동기화")
    @PostMapping("/krems/stat/monthly")
    public ResponseEntity<ApiResponse<String>> syncKremsStatMonthly(
            @RequestParam String searchDate) {
        syncService.syncKremsStatMonthly(searchDate);
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }
}
