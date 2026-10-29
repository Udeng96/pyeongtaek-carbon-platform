package com.pyeongtaek.reward.controller;

import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.dto.reward.ReqRewardData;
import com.pyeongtaek.reward.dto.reward.RewardDelivery;
import com.pyeongtaek.reward.service.RewardService;
import com.pyeongtaek.reward.utils.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Reward", description = "G4 리워드 연계 API")
@RestController
@RequestMapping("/api/G6")
@RequiredArgsConstructor
public class RewardController {

    private final RewardService rewardService;

    @Operation(summary = "리워드 활동 정보 수신",
            description = "IF-G6CP-G4-R002. 리워드를 저장하고 G5 최종 적립 결과를 동기로 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/rewardData")
    public ResponseEntity<ApiResponse<RewardDelivery>> rewardData(@Valid @RequestBody ReqRewardData req,
                                                        HttpServletRequest request) {

        return ResponseEntity.ok(rewardService.receive(req, RequestUtils.clientIp(request)));
    }
}
