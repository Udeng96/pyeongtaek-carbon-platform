package com.pyeongtaek.sendreward.controller;

import com.pyeongtaek.sendreward.dto.citycube.RewardDelivery;
import com.pyeongtaek.sendreward.service.RewardSendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** reward가 호출하는 내부 API. 기본 바인딩은 127.0.0.1이며 외부 nginx에 노출하지 않는다. */
@RestController
@RequestMapping("/api/send")
@RequiredArgsConstructor
public class RewardSendController {
    private final RewardSendService service;

    @PostMapping("/activities/{id}")
    public RewardDelivery send(@PathVariable Long id) { return service.send(id); }
}
