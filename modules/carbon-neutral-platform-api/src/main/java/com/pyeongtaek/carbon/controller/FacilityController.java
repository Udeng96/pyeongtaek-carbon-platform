package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.entity.g3.G3Device;
import com.pyeongtaek.carbon.repository.g3.G3DeviceRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineRepository;
import com.pyeongtaek.carbon.service.PetlangRobotService;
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
    private final PetlangRobotService petlangRobotService;

    /**
     * 표시할 등록 장비와 실제 수집 대상의 범위를 구분한다.
     * 측정값이 없는 등록 장비도 목록에서 유지한다.
     */
    private static final String SOIL_MODEL = "SOIL_ANALYZER_01";
    private static final List<String> CARBON_MODELS = List.of("CARBON_DEVICE_01", "CARBON_CAPTURE_01");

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

    @Operation(summary = "G3 탄소포집기 목록")
    @GetMapping("/carbon-collectors")
    public List<Map<String, Object>> getCarbonCollectors() {
        return g3DeviceRepository.findAll().stream()
            .filter(d -> CARBON_MODELS.contains(d.getModelId()))
            .map(this::toDeviceRow)
            .toList();
    }

    /**
     * 현재 상태 및 마지막 확인 위치를 조회한다.
     * 위치와 갱신 시각을 함께 반환하고 미확인 위치는 null일 수 있다.
     */
    @Operation(summary = "G4 수거로봇 현재 상태")
    @GetMapping("/robots")
    public List<Map<String, Object>> getRobots() {
        return petlangRobotService.getRobots();
    }

    @Operation(summary = "G3 토양IoT 목록")
    @GetMapping("/soil-iots")
    public List<Map<String, Object>> getSoilIots() {
        return g3DeviceRepository.findAll().stream()
            .filter(d -> SOIL_MODEL.equals(d.getModelId()))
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
