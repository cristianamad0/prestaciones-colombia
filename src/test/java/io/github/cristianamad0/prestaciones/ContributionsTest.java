package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Expected values come from an independent calculation with exact fractions. */
class ContributionsTest {

  private static final YearMonth SEPTEMBER_2026 = YearMonth.of(2026, 9);
  private static final BigDecimal MINIMUM = new BigDecimal("1750905");

  private static BigDecimal n(String value) {
    return new BigDecimal(value);
  }

  private static BigDecimal minimumWages(long count) {
    return MINIMUM.multiply(BigDecimal.valueOf(count));
  }

  /** Checks one line: worker, employer and PILA total. */
  private static void line(
      Contributions c, Subsystem s, String worker, String employer, String total) {
    Contribution item = c.item(s).orElseThrow(() -> new AssertionError("missing " + s));
    assertEquals(n(worker), item.worker(), s + " worker");
    assertEquals(n(employer), item.employer(), s + " employer");
    assertEquals(n(total), item.total(), s + " total");
    assertEquals(item.total(), item.worker().add(item.employer()), s + " adds up");
  }

  private static void totals(Contributions c, String worker, String employer, String total) {
    assertEquals(n(worker), c.worker(), "worker");
    assertEquals(n(employer), c.employer(), "employer");
    assertEquals(n(total), c.total(), "total");
  }

  private static List<Subsystem> subsystems(Contributions c) {
    return c.items().stream().map(Contribution::subsystem).toList();
  }

  @Test
  void minimumWageWithTheExemption() {
    Contributions c = Contributions.builder(MINIMUM, SEPTEMBER_2026).exemptEmployer().calculate();
    assertEquals(MINIMUM, c.socialSecurityBase());
    assertEquals(MINIMUM, c.payrollBase());
    assertTrue(c.exemptionApplied());
    line(c, Subsystem.HEALTH, "70036", "64", "70100");
    line(c, Subsystem.PENSION, "70036", "210164", "280200");
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "9200", "9200");
    line(c, Subsystem.FAMILY_COMPENSATION, "0", "70100", "70100");
    assertEquals(
        List.of(Subsystem.HEALTH, Subsystem.PENSION, Subsystem.OCCUPATIONAL_RISK,
            Subsystem.FAMILY_COMPENSATION),
        subsystems(c));
    totals(c, "140072", "289528", "429600");
    assertEquals(BigDecimal.ZERO, c.amount(Subsystem.ICBF));
  }

  @Test
  void minimumWageWithoutTheExemption() {
    Contributions c = Contributions.builder(MINIMUM, SEPTEMBER_2026).calculate();
    assertFalse(c.exemptionApplied());
    line(c, Subsystem.HEALTH, "70036", "148864", "218900");
    line(c, Subsystem.PENSION, "70036", "210164", "280200");
    line(c, Subsystem.ICBF, "0", "52600", "52600");
    line(c, Subsystem.SENA, "0", "35100", "35100");
    totals(c, "140072", "526028", "666100");
  }

  @Test
  void solidarityFundFromFourMinimumWages() {
    Contributions c = Contributions.builder(n("8000000"), SEPTEMBER_2026)
        .riskClass(RiskClass.III)
        .exemptEmployer()
        .calculate();
    line(c, Subsystem.HEALTH, "320000", "0", "320000");
    line(c, Subsystem.SOLIDARITY_FUND, "40000", "0", "40000");
    line(c, Subsystem.SUBSISTENCE_FUND, "40000", "0", "40000");
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "194900", "194900");
    totals(c, "720000", "1474900", "2194900");
  }

  @Test
  void fourMinimumWagesExactlyPayTheFundAndOnePesoLessDoesNot() {
    Contributions four = Contributions.builder(minimumWages(4), SEPTEMBER_2026).calculate();
    line(four, Subsystem.SOLIDARITY_FUND, "35018", "82", "35100");
    line(four, Subsystem.SUBSISTENCE_FUND, "35018", "82", "35100");
    totals(four, "630326", "2103074", "2733400");

    Contributions below =
        Contributions.builder(minimumWages(4).subtract(BigDecimal.ONE), SEPTEMBER_2026).calculate();
    assertFalse(below.item(Subsystem.SOLIDARITY_FUND).isPresent());
    assertFalse(below.item(Subsystem.SUBSISTENCE_FUND).isPresent());
    totals(below, "560290", "2102910", "2663200");
  }

  @Test
  void subsistenceGrowsFromSixteenMinimumWages() {
    Contributions sixteen = Contributions.builder(minimumWages(16), SEPTEMBER_2026).calculate();
    line(sixteen, Subsystem.SOLIDARITY_FUND, "140072", "28", "140100");
    line(sixteen, Subsystem.SUBSISTENCE_FUND, "196101", "99", "196200");
    assertEquals(n("0.7"), sixteen.item(Subsystem.SUBSISTENCE_FUND).orElseThrow().workerRate());
    totals(sixteen, "2577331", "8410969", "10988300");

    Contributions twenty = Contributions.builder(minimumWages(20), SEPTEMBER_2026).calculate();
    line(twenty, Subsystem.SUBSISTENCE_FUND, "455235", "65", "455300");
    assertEquals(n("1.3"), twenty.item(Subsystem.SUBSISTENCE_FUND).orElseThrow().workerRate());

    Contributions above =
        Contributions.builder(minimumWages(20).add(BigDecimal.ONE), SEPTEMBER_2026).calculate();
    line(above, Subsystem.SUBSISTENCE_FUND, "525272", "28", "525300");
    assertEquals(n("1.5"), above.item(Subsystem.SUBSISTENCE_FUND).orElseThrow().workerRate());
    totals(above, "3501811", "10513389", "14015200");
  }

  @Test
  void integralSalaryUsesSeventyPercent() {
    Contributions c = Contributions.builder(n("30000000"), SEPTEMBER_2026)
        .integralSalary()
        .exemptEmployer()
        .calculate();
    assertEquals(n("21000000"), c.socialSecurityBase());
    assertEquals(n("21000000"), c.payrollBase());
    assertFalse(c.exemptionApplied(), "13 minimum wages or more are never exempt");
    line(c, Subsystem.HEALTH, "840000", "1785000", "2625000");
    line(c, Subsystem.PENSION, "840000", "2520000", "3360000");
    line(c, Subsystem.SOLIDARITY_FUND, "105000", "0", "105000");
    line(c, Subsystem.SUBSISTENCE_FUND, "105000", "0", "105000");
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "109700", "109700");
    line(c, Subsystem.FAMILY_COMPENSATION, "0", "840000", "840000");
    line(c, Subsystem.ICBF, "0", "630000", "630000");
    line(c, Subsystem.SENA, "0", "420000", "420000");
    totals(c, "1890000", "6304700", "8194700");
  }

  @Test
  void socialSecurityBaseIsCappedButThePayrollBaseIsNot() {
    Contributions c = Contributions.builder(n("60000000"), SEPTEMBER_2026).calculate();
    assertEquals(n("43772625"), c.socialSecurityBase());
    assertEquals(n("60000000"), c.payrollBase());
    line(c, Subsystem.HEALTH, "1750905", "3720695", "5471600");
    line(c, Subsystem.SOLIDARITY_FUND, "218863", "37", "218900");
    line(c, Subsystem.SUBSISTENCE_FUND, "656589", "11", "656600");
    line(c, Subsystem.FAMILY_COMPENSATION, "0", "2400000", "2400000");
    totals(c, "4377262", "14602038", "18979300");
  }

  @Test
  void nonSalaryPaymentsAboveFortyPercentGoIntoTheSocialSecurityBaseOnly() {
    // The UGPP's example: salary 5.000.000 and a non-salary bonus of 4.000.000.
    Contributions c = Contributions.builder(n("5000000"), SEPTEMBER_2026)
        .nonSalaryPayments(n("4000000"))
        .calculate();
    assertEquals(n("5400000"), c.socialSecurityBase());
    assertEquals(n("5000000"), c.payrollBase());
    totals(c, "432000", "1585200", "2017200");

    Contributions within = Contributions.builder(n("5000000"), SEPTEMBER_2026)
        .nonSalaryPayments(n("3000000"))
        .calculate();
    assertEquals(n("5000000"), within.socialSecurityBase());
  }

  @Test
  void partialMonthsAreProportionalWithTheMinimumWageAsFloor() {
    Contributions half = Contributions.builder(MINIMUM, SEPTEMBER_2026)
        .days(15)
        .exemptEmployer()
        .calculate();
    assertEquals(n("875453"), half.socialSecurityBase());
    line(half, Subsystem.HEALTH, "35018", "82", "35100");
    totals(half, "70036", "144864", "214900");

    Contributions week = Contributions.builder(MINIMUM, SEPTEMBER_2026)
        .days(7)
        .exemptEmployer()
        .calculate();
    assertEquals(n("408545"), week.socialSecurityBase());
    totals(week, "32684", "67716", "100400");
  }

  @Test
  void theSolidarityFundLooksAtTheMonthlyIncomeInPartialMonths() {
    Contributions c = Contributions.builder(n("8000000"), SEPTEMBER_2026)
        .days(10)
        .riskClass(RiskClass.V)
        .calculate();
    assertEquals(n("2666667"), c.socialSecurityBase());
    line(c, Subsystem.SOLIDARITY_FUND, "13333", "67", "13400");
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "185700", "185700");
    totals(c, "240000", "972800", "1212800");
  }

  @Test
  void pensionersOnlyPayHealth() {
    Contributions c = Contributions.builder(n("9000000"), SEPTEMBER_2026)
        .pensioner()
        .exemptEmployer()
        .calculate();
    assertEquals(
        List.of(Subsystem.HEALTH, Subsystem.OCCUPATIONAL_RISK, Subsystem.FAMILY_COMPENSATION),
        subsystems(c));
    totals(c, "360000", "407000", "767000");
  }

  @Test
  void theExemptionStopsAtTenMinimumWagesIncludingVariablePay() {
    Contributions ten = Contributions.builder(minimumWages(10), SEPTEMBER_2026)
        .exemptEmployer()
        .calculate();
    assertFalse(ten.exemptionApplied());
    totals(ten, "1575814", "5256886", "6832700");

    Contributions variable = Contributions.builder(n("17000000"), SEPTEMBER_2026)
        .variablePay(n("600000"))
        .exemptEmployer()
        .calculate();
    assertFalse(variable.exemptionApplied());
    assertEquals(n("17600000"), variable.socialSecurityBase());
    totals(variable, "1584000", "5283900", "6867900");
  }

  @Test
  void earlierYearsUseTheirMinimumWage() {
    Contributions c = Contributions.builder(n("1300000"), YearMonth.of(2024, 3))
        .riskClass(RiskClass.II)
        .exemptEmployer()
        .calculate();
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "13600", "13600");
    totals(c, "104000", "221600", "325600");
  }

  @Test
  void customArlRate() {
    Contributions c = Contributions.builder(MINIMUM, SEPTEMBER_2026)
        .occupationalRiskRate(n("0.696"))
        .exemptEmployer()
        .calculate();
    // 1.750.905 × 0,696 % = 12.186,3 → 12.200
    line(c, Subsystem.OCCUPATIONAL_RISK, "0", "12200", "12200");
    assertTrue(c.item(Subsystem.OCCUPATIONAL_RISK).orElseThrow().detail().contains("ARL"));
  }

  @Test
  void tableInSpanish() {
    String table = Contributions.builder(MINIMUM, SEPTEMBER_2026).exemptEmployer().calculate()
        .toString();
    assertTrue(table.startsWith("Aportes de 2026-09 (30 días)"), table);
    assertTrue(table.contains("IBC salud, pensión y ARL: 1.750.905"), table);
    assertTrue(table.contains("art. 114-1 ET"), table);
    assertTrue(table.contains("429.600"), table);
  }

  @Test
  void refusesWhatItCannotHandle() {
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, YearMonth.of(2027, 4))
            .wageParameters(new WageParameters(2027, n("1900000"), n("270000")))
            .calculate());
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, YearMonth.of(2027, 1)).calculate());
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, SEPTEMBER_2026)
            .wageParameters(WageParameters.of(2025))
            .calculate());
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(n("20000000"), SEPTEMBER_2026).integralSalary().calculate());
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, SEPTEMBER_2026).days(0));
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, SEPTEMBER_2026).days(31));
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(BigDecimal.ZERO, SEPTEMBER_2026));
    assertThrows(IllegalArgumentException.class,
        () -> Contributions.builder(MINIMUM, SEPTEMBER_2026).occupationalRiskRate(n("9")));
  }

  @Test
  void aKnownYearBeforeTheReformCanBePassedByHand() {
    Contributions c = Contributions.builder(n("1900000"), YearMonth.of(2027, 3))
        .wageParameters(new WageParameters(2027, n("1900000"), n("270000")))
        .exemptEmployer()
        .calculate();
    assertEquals(n("1900000"), c.socialSecurityBase());
    // 76.000 health, 304.000 pension, 9.918 → 10.000 ARL, 76.000 family fund
    totals(c, "152000", "314000", "466000");
  }
}
