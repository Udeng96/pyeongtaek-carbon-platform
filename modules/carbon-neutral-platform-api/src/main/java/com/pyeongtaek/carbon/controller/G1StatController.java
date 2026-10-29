package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.G1StatQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Tag(name = "G1 Stat (DB)", description = "적재된 BEMS·KREMS 통계 조회 — 화면은 G1 API 대신 이것을 쓴다")
@RestController
@RequestMapping("/api/stats/g1")
@RequiredArgsConstructor
public class G1StatController {

    private final G1StatQueryService service;

    @Operation(summary = "BEMS 건물 에너지 통계 (da: 시간별 합산, mo: 월별 테이블). from~to 또는 searchDate 하나")
    @GetMapping("/bems")
    public List<Map<String, Object>> bems(@RequestParam String period,
                                          @RequestParam String type,
                                          @RequestParam(required = false) String searchDate,
                                          @RequestParam(required = false) String from,
                                          @RequestParam(required = false) String to) {
        return service.bems(period, type, from(searchDate, from), to(searchDate, from, to));
    }

    @Operation(summary = "KREMS 태양광 발전 통계 (ho: 시간별, da: 시간별 합산, mo: 월별 테이블·미적재 달은 시간별 합산). from~to 또는 searchDate 하나")
    @GetMapping("/krems")
    public List<Map<String, Object>> krems(@RequestParam String period,
                                           @RequestParam(defaultValue = "pv") String type,
                                           @RequestParam(required = false) String searchDate,
                                           @RequestParam(required = false) String from,
                                           @RequestParam(required = false) String to) {
        return service.krems(period, type, from(searchDate, from), to(searchDate, from, to));
    }

    @Operation(summary = "에너지 자립률 — 선택 발전소 생산 ÷ 전체 건물 소비(6종) × 100. 홈 카드와 같은 식")
    @GetMapping("/independence")
    public Map<String, Object> independence(@RequestParam String period,
                                            @RequestParam String from,
                                            @RequestParam String to,
                                            @RequestParam(required = false) List<Integer> plantSeqs) {
        return service.independence(period, from, to, plantSeqs);
    }

    private static String from(String searchDate, String from) {
        if (from != null) return from;
        if (searchDate != null) return searchDate;
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "searchDate 또는 from 이 필요하다");
    }

    private static String to(String searchDate, String from, String to) {
        return to != null ? to : from(searchDate, from);
    }
}
