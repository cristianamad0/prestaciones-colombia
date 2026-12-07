package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProvisionsAndWagesTest {

  @Test
  void monthlyProvisionsOfTheMinimumWage() {
    Provisions p = Provisions.monthly(new BigDecimal("1750905"), 2026);
    assertEquals(new BigDecimal("166667"), p.severance());
    assertEquals(new BigDecimal("20000"), p.severanceInterest());
    assertEquals(new BigDecimal("166667"), p.serviceBonus());
    assertEquals(new BigDecimal("72954"), p.vacation());
    assertEquals(new BigDecimal("426288"), p.total());
  }

  @Test
  void integralSalaryOnlyProvisionsVacations() {
    Provisions p = Provisions.integralSalary(new BigDecimal("24000000"));
    assertEquals(BigDecimal.ZERO, p.severance());
    assertEquals(new BigDecimal("1000000"), p.vacation());
    assertEquals(new BigDecimal("1000000"), p.total());
  }

  @Test
  void knowsTheDecreedValues() {
    WageParameters w = WageParameters.of(2026);
    assertEquals(new BigDecimal("1750905"), w.minimumWage());
    assertEquals(new BigDecimal("249095"), w.transportAllowance());
    assertEquals(new BigDecimal("3501810"), w.transportAllowanceLimit());
    assertEquals(new BigDecimal("17509050"), w.tenMinimumWages());
    assertEquals(new BigDecimal("22761765"), w.integralSalaryMinimum());
    assertTrue(w.hasTransportAllowance(new BigDecimal("3501810")));
    assertFalse(w.hasTransportAllowance(new BigDecimal("3501811")));
    assertEquals(new BigDecimal("140606"), WageParameters.of(2023).transportAllowance());
    assertEquals(new BigDecimal("1423500"), WageParameters.of(2025).minimumWage());
    assertEquals(2018, WageParameters.firstKnownYear());
    assertEquals(2026, WageParameters.lastKnownYear());
    assertFalse(WageParameters.find(2017).isPresent());
    assertThrows(IllegalArgumentException.class, () -> WageParameters.of(2027));
    assertThrows(
        IllegalArgumentException.class,
        () -> new WageParameters(2027, BigDecimal.ZERO, BigDecimal.ZERO));
  }
}
