package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SettlementTest {

  private static BigDecimal pesos(String value) {
    return new BigDecimal(value);
  }

  /** Minimum wage 2026, dismissed on 15 September 2026 after 583 days, 15 vacation days taken. */
  @Test
  void aCompleteSettlement() {
    Settlement s =
        Settlement.builder(LocalDate.of(2025, 2, 3), LocalDate.of(2026, 9, 15), pesos("1750905"))
            .vacationDaysTaken(pesos("15"))
            .unpaidSalarySince(LocalDate.of(2026, 9, 1))
            .dismissedWithoutJustCause(Contract.indefinite())
            .calculate();

    assertEquals(pesos("249095"), s.monthlyTransportAllowance());
    assertEquals(pesos("875453"), s.amount(Concept.UNPAID_SALARY));
    assertEquals(pesos("124548"), s.amount(Concept.UNPAID_TRANSPORT_ALLOWANCE));

    SettlementItem severance = s.item(Concept.SEVERANCE).orElseThrow();
    assertEquals(LocalDate.of(2026, 1, 1), severance.from());
    assertEquals(255, severance.days());
    assertEquals(pesos("2000000"), severance.base());
    assertEquals(pesos("1416667"), severance.amount());
    assertEquals("2.000.000 × 255 / 360", severance.detail());

    assertEquals(pesos("120417"), s.amount(Concept.SEVERANCE_INTEREST));

    SettlementItem bonus = s.item(Concept.SERVICE_BONUS).orElseThrow();
    assertEquals(LocalDate.of(2026, 7, 1), bonus.from());
    assertEquals(75, bonus.days());
    assertEquals(pesos("416667"), bonus.amount());

    SettlementItem vacation = s.item(Concept.VACATION).orElseThrow();
    assertEquals(583, vacation.days());
    assertEquals(pesos("1750905"), vacation.base());
    assertEquals(pesos("542294"), vacation.amount());

    SettlementItem compensation = s.item(Concept.DISMISSAL_COMPENSATION).orElseThrow();
    assertEquals(pesos("2473964"), compensation.amount());
    assertTrue(compensation.detail().contains("42,39 días"));

    assertEquals(pesos("5970010"), s.total());
    assertEquals(7, s.items().size());
  }

  @Test
  void theTransportAllowanceStopsAboveTwoMinimumWages() {
    Settlement above =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pesos("4000000"))
            .calculate();
    assertEquals(BigDecimal.ZERO, above.monthlyTransportAllowance());
    assertEquals(pesos("4000000"), above.amount(Concept.SEVERANCE));

    Settlement atTheLimit =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pesos("3501810"))
            .calculate();
    assertEquals(pesos("249095"), atTheLimit.monthlyTransportAllowance());
    assertEquals(pesos("3750905"), atTheLimit.amount(Concept.SEVERANCE));
    // Never in vacations: 3.501.810 × 360 / 720.
    assertEquals(pesos("1750905"), atTheLimit.amount(Concept.VACATION));
  }

  @Test
  void unpaidLeaveIsSubtractedOnceFromEachPeriod() {
    Settlement s =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pesos("2000000"))
            .unpaidLeave(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 19))
            .unpaidLeave(LocalDate.of(2026, 3, 15), LocalDate.of(2026, 3, 24))
            .unpaidLeave(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5))
            .calculate();
    assertEquals(340, s.item(Concept.SEVERANCE).orElseThrow().days());
    assertEquals(pesos("2124145"), s.amount(Concept.SEVERANCE));
    assertEquals(pesos("240736"), s.amount(Concept.SEVERANCE_INTEREST));
    assertEquals(175, s.item(Concept.SERVICE_BONUS).orElseThrow().days());
    assertEquals(pesos("1093310"), s.amount(Concept.SERVICE_BONUS));
    assertEquals(pesos("944444"), s.amount(Concept.VACATION));
  }

  @Test
  void anIntegralSalaryOnlyHasVacationsAndCompensation() {
    Settlement s =
        Settlement.builder(LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30), pesos("25000000"))
            .integralSalary()
            .averageVariablePay(pesos("1000000"))
            .dismissedWithoutJustCause(Contract.indefinite())
            .calculate();
    assertFalse(s.item(Concept.SEVERANCE).isPresent());
    assertFalse(s.item(Concept.SERVICE_BONUS).isPresent());
    assertEquals(BigDecimal.ZERO, s.monthlyTransportAllowance());
    assertEquals(pesos("12500000"), s.amount(Concept.VACATION));
    assertEquals(pesos("16666667"), s.amount(Concept.DISMISSAL_COMPENSATION));
    assertEquals(pesos("29166667"), s.total());

    assertThrows(
        IllegalArgumentException.class,
        () ->
            Settlement.builder(
                    LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), pesos("20000000"))
                .integralSalary()
                .calculate());
  }

  @Test
  void variablePayGoesToCesantiasAndPrimaButNotToVacationsByDefault() {
    Settlement s =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pesos("2000000"))
            .averageVariablePay(pesos("300000"))
            .calculate();
    // 2.000.000 + 300.000 + 249.095: eligibility looks at the fixed salary only.
    assertEquals(pesos("2549095"), s.amount(Concept.SEVERANCE));
    assertEquals(pesos("1000000"), s.amount(Concept.VACATION));

    Settlement commissions =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pesos("2000000"))
            .averageVariablePayForVacation(pesos("300000"))
            .calculate();
    assertEquals(pesos("1150000"), commissions.amount(Concept.VACATION));
  }

  @Test
  void periodsStartAtTheHireDateWhenItIsLater() {
    Settlement s =
        Settlement.builder(LocalDate.of(2026, 8, 16), LocalDate.of(2026, 10, 15), pesos("1750905"))
            .calculate();
    assertEquals(LocalDate.of(2026, 8, 16), s.item(Concept.SEVERANCE).orElseThrow().from());
    assertEquals(60, s.item(Concept.SERVICE_BONUS).orElseThrow().days());
    assertEquals(pesos("333333"), s.amount(Concept.SERVICE_BONUS));
  }

  @Test
  void yearsTheLibraryDoesNotKnowNeedTheirWages() {
    Settlement.Builder unknown =
        Settlement.builder(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 15), pesos("2000000"));
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, unknown::calculate);
    assertTrue(e.getMessage().contains("2027"));

    Settlement withWages =
        Settlement.builder(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 15), pesos("2000000"))
            .wageParameters(new WageParameters(2027, pesos("1900000"), pesos("270000")))
            .calculate();
    assertEquals(pesos("270000"), withWages.monthlyTransportAllowance());
    assertEquals(75, withWages.item(Concept.SEVERANCE).orElseThrow().days());

    Settlement withAllowance =
        Settlement.builder(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 15), pesos("2000000"))
            .transportAllowance(BigDecimal.ZERO)
            .dismissedWithoutJustCause(Contract.fixedTerm(LocalDate.of(2027, 6, 30)))
            .calculate();
    assertEquals(pesos("7000000"), withAllowance.amount(Concept.DISMISSAL_COMPENSATION));
  }

  @Test
  void pendingVacationDaysCanBeGivenDirectly() {
    Settlement s =
        Settlement.builder(LocalDate.of(2024, 1, 1), LocalDate.of(2026, 12, 31), pesos("3000000"))
            .pendingVacationDays(pesos("7.5"))
            .calculate();
    assertEquals(pesos("750000"), s.amount(Concept.VACATION));
  }

  @Test
  void rejectsDatesOutsideTheContract() {
    assertThrows(
        IllegalArgumentException.class,
        () -> Settlement.builder(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 30), pesos("1")));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            Settlement.builder(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 9, 30), pesos("2000000"))
                .severanceFrom(LocalDate.of(2026, 1, 1))
                .calculate());
    assertThrows(
        IllegalArgumentException.class,
        () ->
            Settlement.builder(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 9, 30), pesos("2000000"))
                .unpaidLeave(LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 9)));
  }

  @Test
  void printsATableInSpanish() {
    String table =
        Settlement.builder(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), pesos("1750905"))
            .calculate()
            .toString();
    assertTrue(table.contains("Prima de servicios"));
    assertTrue(table.contains("1.000.000"));
    assertTrue(table.contains("Total"));
  }
}
