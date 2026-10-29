package com.pyeongtaek.reward.controller;

import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.dto.reward.ResRewardCode;
import com.pyeongtaek.reward.service.RewardCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "RewardCode", description = "적립 코드 조회 API")
@RestController
@RequestMapping("/api/G6")
@RequiredArgsConstructor
public class RewardCodeController {

    private final RewardCodeService rewardCodeService;

    @Operation(summary = "적립 코드 조회",
            description = "서비스 코드(G1~G4)별 적립 코드와 한도를 조회한다. 인증이 필요 없다.")
    @GetMapping("/rewardCode")
    public ResponseEntity<ApiResponse<List<ResRewardCode>>> rewardCode(
            @Parameter(description = "서비스 코드 (G1~G4)", example = "G3")
            @RequestParam(required = false) String serviceCd) {

        return ResponseEntity.ok(rewardCodeService.findByServiceCd(serviceCd));
    }
}
