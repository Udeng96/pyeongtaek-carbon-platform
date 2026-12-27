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

    /** 등록 장비의 표시 범위와 수집 범위를 분리하는 검증. */
    @Test void listsEveryRegisteredDeviceInItsOwnColumn() {
        var repo = mock(G3DeviceRepository.class);
        when(repo.findAll()).thenReturn(List.of(
                G3Device.builder().dvcPkId("legacy-carbon").modelId("CARBON_CAPTURE_01").build(),
                G3Device.builder().dvcPkId("legacy-soil").modelId("SOIL_ANALYZER_01").build(),
                G3Device.builder().dvcPkId("fixture-carbon").modelId("CARBON_DEVICE_01").build()));
        var controller = new FacilityController(mock(PetlangMachineRepository.class), repo, mock(PetlangRobotService.class));

        assertEquals(List.of("legacy-carbon", "fixture-carbon"),
                controller.getCarbonCollectors().stream().map(r -> r.get("id")).toList());
        assertEquals(List.of("legacy-soil"),
                controller.getSoilIots().stream().map(r -> r.get("id")).toList());
    }

    /** 분류에 없는 모델은 어느 칸에도 넣지 않는다. 제공처가 시험 장비를 올릴 수 있다. */
    @Test void ignoresUnknownModels() {
        var repo = mock(G3DeviceRepository.class);
        when(repo.findAll()).thenReturn(List.of(
                G3Device.builder().dvcPkId("test-rig").modelId("TEST_DEVICE_99").build()));
        var controller = new FacilityController(mock(PetlangMachineRepository.class), repo, mock(PetlangRobotService.class));

        assertEquals(List.of(), controller.getCarbonCollectors().stream().map(r -> r.get("id")).toList());
        assertEquals(List.of(), controller.getSoilIots().stream().map(r -> r.get("id")).toList());
    }
}
