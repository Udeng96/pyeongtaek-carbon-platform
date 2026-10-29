package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.entity.g3.G3Device;
import com.pyeongtaek.carbon.repository.g3.G3DeviceRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "Facility", description = "시설 공간 정보 - 수거기/디바이스 목록")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class FacilityController {

    private final PetlangMachineRepository petlangMachineRepository;
    private final G3DeviceRepository g3DeviceRepository;
    private final com.pyeongtaek.carbon.service.G3DataService g3Data;

    @Operation(summary = "G4 PET 수거기 목록")
    @GetMapping("/pet-collectors")
    public List<Map<String, Object>> getPetCollectors() {
        return petlangMachineRepository.findAll().stream()
            .map(m -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", m.getMachineCode());
                row.put("name", m.getName());
                row.put("addr", m.getLocation() != null ? m.getLocation() : "");
                row.put("lat", m.getLatitude());
                row.put("lon", m.getLongitude());
                row.put("serialNo", m.getMachineCode());
                row.put("todayCount", 0);
                row.put("totalCount", 0);
                return row;
            })
            .toList();
    }

    /**
     * 모델명을 박아 두면 개발·시험 장비까지 화면에 나온다. 운영 장비를 가리는 기준은
     * g3.allowed-models 한 곳에 있으므로 그것을 따른다 (데이터 건강도도 같은 기준이다).
     */
    @Operation(summary = "G3 탄소포집기 목록")
    @GetMapping("/carbon-collectors")
    public List<Map<String, Object>> getCarbonCollectors() {
        var allowed = g3Data.models();
        return g3DeviceRepository.findAll().stream()
            .filter(d -> allowed.contains(d.getModelId()))
            .map(this::toDeviceRow)
            .toList();
    }

    @Operation(summary = "G3 토양IoT 목록")
    @GetMapping("/soil-iots")
    public List<Map<String, Object>> getSoilIots() {
        var allowed = g3Data.models();
        return g3DeviceRepository.findAll().stream()
            .filter(d -> allowed.contains(d.getModelId()) && "SOIL_ANALYZER_01".equals(d.getModelId()))
            .map(this::toDeviceRow)
            .toList();
    }

    private Map<String, Object> toDeviceRow(G3Device d) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", d.getDvcPkId());
        row.put("name", d.getDvcNm());
        row.put("lat", d.getCoordy());
        row.put("lon", d.getCoordx());
        row.put("modelId", d.getModelId());
        row.put("status", d.getDvcSt());
        row.put("useYn", d.getDvcUseYn());
        return row;
    }
}
