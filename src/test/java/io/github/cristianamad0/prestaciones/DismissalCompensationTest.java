package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DismissalCompensationTest {

  private static final LocalDate HIRED = LocalDate.of(2023, 3, 1);
  private static final LocalDate ENDED = LocalDate.of(2026, 8, 30);

  private static DismissalCompensation indefinite(String salary) {
    return DismissalCompensation.calculate(
        Contract.indefinite(), HIRED, ENDED, new BigDecimal(salary));
  }

  @Test
  void underTenMinimumWagesThirtyDaysThenTwentyPerYear() {
    DismissalCompensation c = indefinite("3000000");
    assertEquals(DismissalCompensation.Rule.INDEFINITE_UNDER_10_MINIMUM_WAGES, c.rule());
    assertEquals(1260, c.serviceDays());
    assertEquals(new BigDecimal("80.00"), c.days());
    assertEquals(new BigDecimal("8000000"), c.amount());
  }

  @Test
  void tenMinimumWagesOrMoreTwentyDaysThenFifteenPerYear() {
    DismissalCompensation c = indefinite("20000000");
    assertEquals(DismissalCompensation.Rule.INDEFINITE_10_MINIMUM_WAGES_OR_MORE, c.rule());
    assertEquals(new BigDecimal("57.50"), c.days());
    assertEquals(new BigDecimal("38333333"), c.amount());
    // Exactly ten minimum wages of 2026 already uses the lower scale.
    assertEquals(
        DismissalCompensation.Rule.INDEFINITE_10_MINIMUM_WAGES_OR_MORE,
        indefinite("17509050").rule());
    assertEquals(
        DismissalCompensation.Rule.INDEFINITE_UNDER_10_MINIMUM_WAGES,
        indefinite("17509049.99").rule());
  }

  @Test
  void theFirstYearOrFractionIsFlat() {
    DismissalCompensation c =
        DismissalCompensation.calculate(
            Contract.indefinite(),
            LocalDate.of(2026, 5, 1),
            LocalDate.of(2026, 8, 10),
            new BigDecimal("3000000"));
    assertEquals(new BigDecimal("30.00"), c.days());
    assertEquals(new BigDecimal("3000000"), c.amount());
  }

  @Test
  void workersWithTenYearsBeforeLey789KeepTheOldScale() {
    DismissalCompensation c =
        DismissalCompensation.calculate(
            Contract.indefinite(),
            LocalDate.of(1990, 5, 1),
            LocalDate.of(2026, 5, 31),
            new BigDecimal("5000000"));
    assertEquals(DismissalCompensation.Rule.INDEFINITE_LEY_50_TRANSITION, c.rule());
    assertEquals(12990, c.serviceDays());
    assertEquals(new BigDecimal("1448.33"), c.days());
    assertEquals(new BigDecimal("241388889"), c.amount());

    DismissalCompensation later =
        DismissalCompensation.calculate(
            Contract.indefinite(),
            LocalDate.of(1992, 12, 28),
            LocalDate.of(2026, 5, 31),
            new BigDecimal("5000000"));
    assertEquals(DismissalCompensation.Rule.INDEFINITE_UNDER_10_MINIMUM_WAGES, later.rule());
  }

  @Test
  void fixedTermPaysTheTimeLeft() {
    DismissalCompensation c =
        DismissalCompensation.calculate(
            Contract.fixedTerm(LocalDate.of(2026, 12, 31)),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 9, 15),
            new BigDecimal("3000000"));
    assertEquals(DismissalCompensation.Rule.FIXED_TERM, c.rule());
    assertEquals(new BigDecimal("105.00"), c.days());
    assertEquals(new BigDecimal("10500000"), c.amount());

    DismissalCompensation atTheEnd =
        DismissalCompensation.calculate(
            Contract.fixedTerm(LocalDate.of(2026, 12, 31)),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 12, 31),
            new BigDecimal("3000000"));
    assertEquals(BigDecimal.ZERO, atTheEnd.amount());
  }

  @Test
  void workOrLaborPaysAtLeastFifteenDays() {
    DismissalCompensation c =
        DismissalCompensation.calculate(
            Contract.workOrLabor(10), HIRED, ENDED, new BigDecimal("3000000"));
    assertEquals(new BigDecimal("15.00"), c.days());
    assertEquals(new BigDecimal("1500000"), c.amount());
    assertEquals(
        new BigDecimal("4000000"),
        DismissalCompensation.calculate(
                Contract.workOrLabor(40), HIRED, ENDED, new BigDecimal("3000000"))
            .amount());
  }

  @Test
  void needsTheMinimumWageOfTheEndYear() {
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                DismissalCompensation.calculate(
                    Contract.indefinite(),
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2027, 2, 1),
                    new BigDecimal("3000000")));
    assertEquals(true, e.getMessage().contains("2027"));
    DismissalCompensation c =
        DismissalCompensation.calculate(
            Contract.indefinite(),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2027, 2, 1),
            new BigDecimal("3000000"),
            new WageParameters(2027, new BigDecimal("1900000"), new BigDecimal("270000")));
    assertEquals(DismissalCompensation.Rule.INDEFINITE_UNDER_10_MINIMUM_WAGES, c.rule());
  }
}
