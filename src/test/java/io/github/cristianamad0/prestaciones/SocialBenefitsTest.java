package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SocialBenefitsTest {

  private static BigDecimal pesos(String value) {
    return new BigDecimal(value);
  }

  /** Minimum wage 2026 (1.750.905) plus transport allowance (249.095), whole year. */
  @Test
  void aYearOnTheMinimumWageOf2026() {
    BigDecimal base = pesos("2000000");
    BigDecimal severance = SocialBenefits.severance(base, 360);
    assertEquals(pesos("2000000"), severance);
    assertEquals(pesos("240000"), SocialBenefits.severanceInterest(severance, 360));
    assertEquals(pesos("1000000"), SocialBenefits.serviceBonus(base, 180));
    // 1.750.905 × 360 / 720 = 875.452,5: rounded half up.
    assertEquals(pesos("875453"), SocialBenefits.vacationPay(pesos("1750905"), 360));
  }

  /** Example published by Gerencie.com: base 3.200.000, 179 days. */
  @Test
  void matchesAPublishedExample() {
    BigDecimal severance = SocialBenefits.severance(pesos("3200000"), 179);
    assertEquals(pesos("1591111"), severance);
    assertEquals(pesos("94936"), SocialBenefits.severanceInterest(severance, 179));
  }

  @Test
  void vacationsSubtractTheDaysTaken() {
    assertEquals(pesos("24.38"), SocialBenefits.vacationDaysEarned(585));
    // 1.750.905 × (585 / 24 − 15) / 30 = 547.157,81
    assertEquals(pesos("547158"), SocialBenefits.vacationPay(pesos("1750905"), 585, pesos("15")));
    assertEquals(BigDecimal.ZERO, SocialBenefits.vacationPay(pesos("1750905"), 100, pesos("15")));
    assertEquals(pesos("875453"), SocialBenefits.pendingVacationPay(pesos("1750905"), pesos("15")));
  }

  @Test
  void salaryOfSomeDays() {
    assertEquals(pesos("875453"), SocialBenefits.forDays(pesos("1750905"), 15));
    assertEquals(pesos("124548"), SocialBenefits.forDays(pesos("249095"), 15));
  }

  @Test
  void rejectsInvalidInput() {
    assertThrows(IllegalArgumentException.class, () -> SocialBenefits.severance(pesos("-1"), 30));
    assertThrows(IllegalArgumentException.class, () -> SocialBenefits.severance(pesos("1.001"), 30));
    assertThrows(IllegalArgumentException.class, () -> SocialBenefits.serviceBonus(pesos("1"), -1));
    assertThrows(NullPointerException.class, () -> SocialBenefits.severance(null, 30));
  }
}
