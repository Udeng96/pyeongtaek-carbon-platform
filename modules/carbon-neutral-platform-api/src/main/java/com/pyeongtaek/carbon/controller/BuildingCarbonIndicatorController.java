package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.BuildingCarbonIndicatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/bems/v1")
public class BuildingCarbonIndicatorController {
    private final BuildingCarbonIndicatorService service;
    @GetMapping("/carbon-indicators")
    public ResponseEntity<ApiResponse<BuildingCarbonIndicatorService.Result>> get(@RequestParam String complexCode) {
        try {
            return ResponseEntity.ok(ApiResponse.success(service.get(complexCode)));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(ApiResponse.fail(e.getReason()));
        }
    }
}
