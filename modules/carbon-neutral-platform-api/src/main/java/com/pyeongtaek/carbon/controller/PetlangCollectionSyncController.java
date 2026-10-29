package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.PetlangCollectionSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "Petlang Collection Sync", description = "PET 수거기 수거 실적 동기화")
@RestController
@RequestMapping("/api/petlang/collection/sync")
@RequiredArgsConstructor
public class PetlangCollectionSyncController {

    private final PetlangCollectionSyncService syncService;

    @Operation(summary = "일별 수거 실적 초기 적재 (petlang.initial-from ~ 어제)")
    @PostMapping("/daily")
    public ResponseEntity<ApiResponse<String>> syncDaily() {
        syncService.initialSyncDaily();
        return ResponseEntity.ok(ApiResponse.success("일별 수거 실적 동기화 완료"));
    }

    @Operation(summary = "지정 구간 재적재 (일별 + 그 구간이 걸친 월별)",
            description = "to 를 생략하면 from 하루만 받는다. 중간에 실패해도 멈추지 않고 끝까지 가며, "
                    + "못 받은 날짜·달을 응답의 failedDays/failedMonths 와 로그에 남긴다. "
                    + "날짜당 약 30초가 걸리므로 구간이 길면 시간이 오래 걸린다.")
    @PostMapping("/range")
    public ResponseEntity<Map<String, Object>> syncRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to == null ? from : to;
        if (end.isBefore(from)) {
            return ResponseEntity.badRequest().body(Map.of("message", "to 가 from 보다 빠릅니다."));
        }
        return ResponseEntity.ok(syncService.syncRange(from, end));
    }

    @Operation(summary = "월별 수거 실적 초기 적재 (초기 적재 시작월 ~ 이번 달)")
    @PostMapping("/monthly")
    public ResponseEntity<ApiResponse<String>> syncMonthly() {
        syncService.initialSyncMonthly();
        return ResponseEntity.ok(ApiResponse.success("월별 수거 실적 동기화 완료"));
    }

    @Operation(summary = "수거기 실시간 통계 조회 (오늘 수거 횟수, 누적 수거 횟수)")
    @GetMapping("/live")
    public ResponseEntity<Map<String, Object>> getLiveStats(@RequestParam String machineCode) {
        return ResponseEntity.ok(syncService.getLiveStats(machineCode));
    }

    @Operation(summary = "연도별 전체 수거 합계 (year 생략 시 올해)",
            description = "해당 연도에 저장된 월별 실적만 합산. 일별·시간별 자료로 보충하지 않음. 통계 연간 조회와 같은 원본.")
    @GetMapping("/yearly-total")
    public ResponseEntity<Map<String, Object>> getYearlyTotalStats(@org.springframework.web.bind.annotation.RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(syncService.getYearlyTotalStats(year));
    }

    @Operation(summary = "시간별 수거 누적 스냅샷 조회 (DB)")
    @GetMapping("/hourly")
    public Map<String, Object> getHourlyStats(
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date) {
        return syncService.getHourlyStats(date == null ? com.pyeongtaek.carbon.service.HomeYear.today() : date);
    }
}
