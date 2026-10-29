package com.pyeongtaek.carbon.service;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EnergyIndependencePrecisionTest {
 @Test void smallPositiveRateDoesNotBecomeZero() {
  assertEquals(new BigDecimal("0.001850"), EnergyIndependenceService.calculateRate(new BigDecimal("846301.794"),new BigDecimal("45756597062.94084")));
  assertEquals(new BigDecimal("10.00"), EnergyIndependenceService.calculateRate(BigDecimal.ONE,BigDecimal.TEN));
  assertNull(EnergyIndependenceService.calculateRate(BigDecimal.ONE,BigDecimal.ZERO));
 }
}
