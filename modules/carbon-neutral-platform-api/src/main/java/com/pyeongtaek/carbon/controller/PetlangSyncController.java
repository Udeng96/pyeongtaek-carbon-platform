package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.PetlangSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Petlang Sync", description = "PET 수거기 데이터 수동 동기화")
@RestController
@RequestMapping("/api/petlang/sync")
@RequiredArgsConstructor
public class PetlangSyncController {

    private final PetlangSyncService syncService;

    @Operation(summary = "수거기 목록 동기화")
    @PostMapping("/machines")
    public ResponseEntity<ApiResponse<String>> syncMachines() {
        syncService.syncMachines();
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }

    @Operation(summary = "수거기 상태 동기화")
    @PostMapping("/machine-status")
    public ResponseEntity<ApiResponse<String>> syncMachineStatus() {
        syncService.syncMachineStatus();
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }
}
