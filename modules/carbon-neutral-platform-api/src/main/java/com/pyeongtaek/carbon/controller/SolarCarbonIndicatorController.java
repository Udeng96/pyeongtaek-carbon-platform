package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.SolarCarbonIndicatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/krems/v1")
public class SolarCarbonIndicatorController {
    private final SolarCarbonIndicatorService service;
    @GetMapping("/carbon-indicators")
    public ResponseEntity<ApiResponse<SolarCarbonIndicatorService.Result>> get(@RequestParam int plantSeq) {
        try {
            return ResponseEntity.ok(ApiResponse.success(service.get(plantSeq)));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(ApiResponse.fail(e.getReason()));
        }
    }
}
