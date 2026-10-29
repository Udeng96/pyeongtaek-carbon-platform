package com.pyeongtaek.carbon.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.dto.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SolarCollectionStatusController {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    @GetMapping("/api/krems/v1/collection-status")
    public ApiResponse<Map<String,Object>> get(
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date) throws Exception {
        var rows=jdbc.queryForList("SELECT *,details::text AS detail_json FROM g1.krems_hourly_sync_status WHERE sync_date=:date",Map.of("date",date));
        if(rows.isEmpty()) return ApiResponse.success(Map.of("sync_date",date,"status","NOT_ATTEMPTED"));
        var result=new LinkedHashMap<>(rows.get(0));
        result.put("details",json.readTree((String)result.remove("detail_json")));
        return ApiResponse.success(result);
    }
}
