package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.controller.FacilityController;
import com.pyeongtaek.carbon.entity.g3.G3Device;
import com.pyeongtaek.carbon.repository.g3.G3DeviceRepository;
import com.pyeongtaek.carbon.repository.petlang.PetlangMachineRepository;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class G3FacilityVisibilityTest {

    /**
     * 시설 목록도 수집 범위(g3.allowed-models)를 따른다. 모델명을 따로 박아 두면
     * 개발·시험 장비가 화면에 남는다 (2026-10-07 사용자 결정으로 종전 분리 방식을 바꿨다).
     */
    @Test void showsOnlyDevicesInTheConfiguredScope() {
        var repo = mock(G3DeviceRepository.class);
        var service = mock(G3DataService.class);
        when(service.models()).thenReturn(List.of("CARBON_DEVICE_01"));
        when(repo.findAll()).thenReturn(List.of(
                G3Device.builder().dvcPkId("legacy-carbon").modelId("CARBON_CAPTURE_01").build(),
                G3Device.builder().dvcPkId("legacy-soil").modelId("SOIL_ANALYZER_01").build(),
                G3Device.builder().dvcPkId("G3-CC-01").modelId("CARBON_DEVICE_01").build()));
        var controller = new FacilityController(mock(PetlangMachineRepository.class), repo, service);

        assertEquals(List.of("G3-CC-01"),
                controller.getCarbonCollectors().stream().map(r -> r.get("id")).toList());
        assertEquals(List.of(),
                controller.getSoilIots().stream().map(r -> r.get("id")).toList());
    }
}
