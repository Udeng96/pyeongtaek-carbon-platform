package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.G3SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "G3 Sync", description = "G3 탄소포집기/토양IoT 디바이스 동기화")
@RestController
@RequestMapping("/api/g3/sync")
@RequiredArgsConstructor
public class G3SyncController {

    private final G3SyncService g3SyncService;

    @Operation(summary = "디바이스 목록 동기화")
    @PostMapping("/devices")
    public ResponseEntity<ApiResponse<String>> syncDevices() {
        g3SyncService.syncDevices();
        return ResponseEntity.ok(ApiResponse.success("완료"));
    }
}
