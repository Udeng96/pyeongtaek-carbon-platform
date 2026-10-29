package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.PetCarbonReductionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/petlang/collection")
public class PetCarbonReductionController {
    private final PetCarbonReductionService service;

    @Operation(summary = "수거기 오늘·누적 소각대체 감축량 및 가스별 배출량 조회")
    @GetMapping("/carbon-reduction")
    public PetCarbonReductionService.Response get(@RequestParam String machineCode) {
        return service.get(machineCode);
    }
}
