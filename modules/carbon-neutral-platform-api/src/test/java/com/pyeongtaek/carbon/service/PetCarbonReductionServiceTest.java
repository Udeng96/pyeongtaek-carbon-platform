package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionHourlyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class PetCarbonReductionServiceTest {
    @Test void matchesWorkbookThousandTonExampleAndGasUnits() {
        var result = PetCarbonReductionService.calculate(1_000_000_000L);
        amount(result.co2Emission(), "2748", "tCO₂");
        amount(result.ch4Emission(), "0.2", "kgCH₄");
        amount(result.n2oEmission(), "52.1", "kgN₂O");
        amount(result.totalCo2Equivalent(), "2764.1552", "tCO₂eq");
    }

    @Test void preservesOriginalGramsAndZero() {
        amount(PetCarbonReductionService.calculate(1499).incinerationWeight(), "0.001499", "t");
        amount(PetCarbonReductionService.calculate(1500).totalCo2Equivalent(), "0.0041462328", "tCO₂eq");
        amount(PetCarbonReductionService.calculate(0).totalCo2Equivalent(), "0", "tCO₂eq");
        assertThrows(IllegalArgumentException.class, () -> PetCarbonReductionService.calculate(-1));
    }

    @Test void usesMachinePeriodTotalsAndDistinguishesMissingFromZero() {
        var repo = mock(PetlangCollectionHourlyRepository.class);
        var service = new PetCarbonReductionService(repo);
        var today = HomeYear.today();
        when(repo.totalsForMachine(eq("M1"), any(), any()))
                .thenReturn(stored("records", 0L, "weight_g", 0L));
        assertNull(service.get("M1").today());
        assertNull(service.get("M1").cumulative());
        when(repo.totalsForMachine("M1", today, today))
                .thenReturn(stored("records", 1L, "weight_g", 0L));
        when(repo.totalsForMachine("M1", LocalDate.of(2025, 9, 1), today))
                .thenReturn(stored("records", 10L, "weight_g", 1_000_000L));
        var result = service.get("M1");
        amount(result.today().totalCo2Equivalent(), "0", "tCO₂eq");
        amount(result.cumulative().totalCo2Equivalent(), "2.7641552", "tCO₂eq");
        assertEquals(LocalDate.of(2025, 9, 1), result.cumulativeFrom());
        verify(repo, times(3)).totalsForMachine("M1", today, today);
        verify(repo, times(3)).totalsForMachine("M1", LocalDate.of(2025, 9, 1), today);
        verifyNoMoreInteractions(repo);
    }

    private static Map<String,Object> stored(Object... pairs) {
        var m = new java.util.HashMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) m.put((String)pairs[i],pairs[i+1]);
        var tons = BigDecimal.valueOf(((Number)m.get("weight_g")).longValue(),6);
        m.put("carbon_reduction_tco2eq", tons.multiply(new BigDecimal("2.7641552")));
        return m;
    }

    private void amount(PetCarbonReductionService.Amount amount, String expected, String unit) {
        assertEquals(0, new BigDecimal(expected).compareTo(amount.value()));
        assertEquals(unit, amount.unit());
    }
}
