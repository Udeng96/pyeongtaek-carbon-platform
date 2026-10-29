package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.CitizenParticipationService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class CitizenParticipationController {
    private final CitizenParticipationService service;

    @Operation(summary = "홈 시민 참여",
            description = "한국시간 지정 연도 리워드 활동의 시민 수(DID 중복 제거)와 해당 활동 중 적립 완료 금액. year 생략 시 올해, 과거 연도는 12월 31일까지.")
    @GetMapping("/citizen-participation")
    public CitizenParticipationService.Summary getStats(@org.springframework.web.bind.annotation.RequestParam(required = false) Integer year) {
        return service.getStats(year);
    }
}
