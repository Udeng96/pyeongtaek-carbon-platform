package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.service.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class MonitoringApiTest {
    @Test void validatesDayAndMonthLimits() {
        var controller = new StatsController(
                mock(HomeCarbonReductionService.class), mock(PetlangCollectionSyncService.class),
                mock(CitizenStatsService.class), mock(EnergyIndependenceService.class),
                mock(DeviceHealthService.class));
        assertThat(controller.getMonitoringStats(LocalDate.of(2026,4,1),LocalDate.of(2026,9,10),"monthly").getStatusCode().value()).isEqualTo(200);
        assertThat(controller.getMonitoringStats(LocalDate.of(2026,3,1),LocalDate.of(2026,9,10),"monthly").getStatusCode().value()).isEqualTo(400);
        assertThat(controller.getMonitoringStats(LocalDate.of(2013,1,1),LocalDate.of(2023,12,31),"yearly").getStatusCode().value()).isEqualTo(200);
        var start = LocalDate.of(2026, 1, 1);
        assertThat(controller.getMonitoringStats(start,start.plusDays(89),"daily").getStatusCode().value()).isEqualTo(200);
        assertThat(controller.getMonitoringStats(start,start.plusDays(90),"daily").getStatusCode().value()).isEqualTo(400);
        assertThat(controller.getMonitoringStats(start,start,"daily").getStatusCode().value()).isEqualTo(200);
        assertThat(controller.getMonitoringStats(start,start,"invalid").getStatusCode().value()).isEqualTo(400);
    }
}
