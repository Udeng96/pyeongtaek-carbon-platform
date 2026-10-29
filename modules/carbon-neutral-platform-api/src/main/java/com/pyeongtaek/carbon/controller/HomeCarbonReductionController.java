package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.HomeCarbonReductionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HomeCarbonReductionController {
    private final HomeCarbonReductionService service;
    @GetMapping("/api/carbon/home/reduction")
    public Map<String,Object> get(@RequestParam(required=false) Integer year) { return service.get(year); }
}
