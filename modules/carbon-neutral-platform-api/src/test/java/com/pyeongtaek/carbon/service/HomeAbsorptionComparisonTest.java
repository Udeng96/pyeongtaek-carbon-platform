package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class HomeAbsorptionComparisonTest {
    final StdgTreeAbsorptionRepository detail = mock(StdgTreeAbsorptionRepository.class);
    final StdgTreeAbsorptionTotalRepository total = mock(StdgTreeAbsorptionTotalRepository.class);
    final CarbonStatsService service = new CarbonStatsService(mock(StdgCarbonEmissionRepository.class),
            detail, total, mock(StdgSoilCarbonRepository.class), mock(StdgSigunAbsorptionRepository.class),
            mock(StdgSigunEmissionRepository.class));

    @Test void currentTotalMatchesDetailYearAndComparesPreviousYearAggregate() {
        when(detail.findMaxYear()).thenReturn((short)2025);
        when(detail.sumTotalNppByYear((short)2025)).thenReturn(new BigDecimal("233646303.1601"));
        when(total.sumTotalNppByYear((short)2024)).thenReturn(new BigDecimal("233646308"));
        var result = service.getHomeSummary();
        assertEquals((short)2025, result.getLatestAbsorptionYear());
        assertEquals((short)2024, result.getPreviousAbsorptionYear());
        assertEquals(new BigDecimal("233646303.1601"), result.getLatestAbsorptionTotal());
        assertEquals(new BigDecimal("0.0"), result.getAbsorptionYoyChange());
        verify(total, never()).findMaxYear();
    }

    @Test void missingOrZeroPreviousValueDoesNotBecomeZeroPercent() {
        when(detail.findMaxYear()).thenReturn((short)2025);
        when(detail.sumTotalNppByYear((short)2025)).thenReturn(BigDecimal.TEN);
        assertNull(service.getHomeSummary().getAbsorptionYoyChange());
        when(total.sumTotalNppByYear((short)2024)).thenReturn(BigDecimal.ZERO);
        assertNull(service.getHomeSummary().getAbsorptionYoyChange());
    }

    @Test void computesSignedPercentageUsingSameDetailSourceWhenAvailable() {
        when(detail.findMaxYear()).thenReturn((short)2025);
        when(detail.sumTotalNppByYear((short)2025)).thenReturn(new BigDecimal("90"));
        when(detail.sumTotalNppByYear((short)2024)).thenReturn(new BigDecimal("100"));
        assertEquals(new BigDecimal("-10.0"), service.getHomeSummary().getAbsorptionYoyChange());
        verifyNoInteractions(total);
    }
    @Test void regionalDefaultUsesLatestDetailAndExplicitYearIsRespected() {
        when(detail.findMaxYear()).thenReturn((short)2025);
        when(total.findMaxYear()).thenReturn((short)2024);
        assertEquals((short)2025, service.getRegionalAbsorption(null).getYear());
        assertEquals((short)2024, service.getRegionalAbsorption((short)2024).getYear());
        verify(detail).sumNppByStdg((short)2025);
        verify(detail).sumNppByStdg((short)2024);
    }
}
