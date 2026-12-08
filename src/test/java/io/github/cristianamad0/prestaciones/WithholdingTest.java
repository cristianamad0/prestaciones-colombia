package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

/** Expected values come from an independent calculation with exact fractions. */
class WithholdingTest {

  private static final YearMonth MARCH_2026 = YearMonth.of(2026, 3);

  private static BigDecimal n(String value) {
    return new BigDecimal(value);
  }

  private static Withholding.Builder pay(String amount) {
    return Withholding.builder(n(amount), MARCH_2026);
  }

  @Test
  void uvtOfEachYear() {
    assertEquals(n("42412"), Withholding.uvt(2023));
    assertEquals(n("47065"), Withholding.uvt(2024));
    assertEquals(n("49799"), Withholding.uvt(2025));
    assertEquals(n("52374"), Withholding.uvt(2026));
  }

  @Test
  void justAboveNinetyFiveUvt() {
    // 7.350.000 with 4 % health, 4 % pension and 1 % solidarity fund (4,2 minimum wages).
    Withholding w = pay("7350000").mandatoryContributions(n("661500")).calculate();
    assertEquals(n("661500"), w.nonTaxableIncome());
    assertEquals(n("6688500"), w.netIncome());
    assertEquals(n("1672125"), w.laborExemption());
    assertEquals(n("5016375"), w.taxableBase());
    assertEquals(n("95.78"), w.taxableBaseUvt());
    // (5.016.375 - 4.975.530) x 19 % = 7.760,55. Rounding the base to 95,78 UVT first gives 7.762.
    assertEquals(n("7761"), w.amount());
    assertFalse(w.limited());
  }

  @Test
  void takesTheWorkersPartOfContributions() {
    Contributions c = Contributions.builder(n("7350000"), MARCH_2026).calculate();
    assertEquals(n("661500"), c.worker());
    assertEquals(n("7761"), pay("7350000").contributions(c).calculate().amount());
  }

  @Test
  void belowNinetyFiveUvtWithholdsNothing() {
    Withholding w = pay("5100000").mandatoryContributions(n("408000")).calculate();
    assertEquals(n("3519000"), w.taxableBase());
    assertEquals(n("67.19"), w.taxableBaseUvt());
    assertEquals(BigDecimal.ZERO, w.amount());
  }

  @Test
  void deductionsAreCappedAndTheUvtLimitCuts() {
    Withholding w = pay("20000000")
        .mandatoryContributions(n("1800000"))
        .housingInterest(n("6000000"))      // up to 100 UVT: 5.237.400
        .dependent()                        // 10 %, up to 32 UVT: 1.675.968
        .prepaidHealth(n("1000000"))        // up to 16 UVT: 837.984
        .voluntarySavings(n("3000000"))
        .calculate();
    assertEquals(n("18200000"), w.netIncome());
    // 40 % would allow 7.280.000; 1.340 UVT a year allows 5.848.430 a month.
    assertEquals(n("5848430"), w.benefitsLimit());
    assertTrue(w.limited());
    assertEquals(BigDecimal.ZERO, w.laborExemption());
    assertEquals(BigDecimal.ZERO, w.exemptSavings());
    assertEquals(n("5848430"), w.deductions());
    assertEquals(n("5848430"), w.benefits());
    assertEquals(n("12351570"), w.taxableBase());
    assertEquals(n("1782472"), w.amount());
  }

  @Test
  void fortyPercentOnlyAsTheDianReadsIt() {
    Withholding withCap = pay("40000000")
        .mandatoryContributions(n("3500000"))
        .voluntarySavings(n("4000000"))
        .dependent()
        .calculate();
    assertTrue(withCap.limited());
    assertEquals(n("1675968"), withCap.deductions());
    assertEquals(n("4000000"), withCap.exemptSavings());
    assertEquals(n("172462"), withCap.laborExemption());
    assertEquals(n("30651570"), withCap.taxableBase());
    assertEquals(n("7506793"), withCap.amount());

    Withholding fortyOnly = pay("40000000")
        .mandatoryContributions(n("3500000"))
        .voluntarySavings(n("4000000"))
        .dependent()
        .fortyPercentLimitOnly()
        .calculate();
    assertFalse(fortyOnly.limited());
    assertEquals(n("14600000"), fortyOnly.benefitsLimit());
    assertEquals(n("3447955"), fortyOnly.laborExemption()); // 790 UVT / 12
    assertEquals(n("27376077"), fortyOnly.taxableBase());
    assertEquals(n("6425880"), fortyOnly.amount());
  }

  @Test
  void theTableIsAppliedAsWrittenAtItsEdges() {
    // Exactly 150 UVT is still in the 19 % row: 55 x 19 % = 10,45 UVT.
    Withholding at = pay("10474800").calculate();
    assertEquals(n("7856100"), at.taxableBase());
    assertEquals(n("547308"), at.amount());
    // One peso more enters the 28 % row, which starts at 10 UVT.
    Withholding above = pay("10474801").calculate();
    assertEquals(n("523740"), above.amount());
  }

  @Test
  void contributionsAboveThePayLeaveNothing() {
    Withholding w = pay("1000000").mandatoryContributions(n("1200000")).calculate();
    assertEquals(BigDecimal.ZERO, w.netIncome());
    assertEquals(BigDecimal.ZERO, w.taxableBase());
    assertEquals(BigDecimal.ZERO, w.amount());
  }

  @Test
  void voluntaryPensionContributionsAreNonTaxableUpToAQuarter() {
    Withholding w = pay("15000000")
        .mandatoryContributions(n("1350000"))
        .voluntaryPensionContributions(n("5000000")) // only 25 % of 15.000.000 counts
        .calculate();
    assertEquals(n("5100000"), w.nonTaxableIncome());
    assertEquals(n("9900000"), w.netIncome());
    assertEquals(n("7425000"), w.taxableBase());
    assertEquals(n("465399"), w.amount());
    assertEquals(n("3750000"), w.yearToDate().voluntaryPensionContributions());
  }

  @Test
  void earlierYears() {
    assertEquals(BigDecimal.ZERO,
        Withholding.builder(n("6000000"), YearMonth.of(2023, 5))
            .mandatoryContributions(n("480000")).dependent().calculate().amount());
    assertEquals(n("246302"),
        Withholding.builder(n("9000000"), YearMonth.of(2024, 5))
            .mandatoryContributions(n("810000")).prepaidHealth(n("500000"))
            .calculate().amount());
    assertEquals(n("372228"),
        Withholding.builder(n("12000000"), YearMonth.of(2025, 5))
            .mandatoryContributions(n("1080000")).housingInterest(n("2000000"))
            .calculate().amount());
  }

  @Test
  void theTwentyFivePercentAsAYearlyQuota() {
    Withholding.YearToDate used = Withholding.YearToDate.NONE;
    BigDecimal[] expected = new BigDecimal[13];
    for (int month = 1; month <= 6; month++) {
      expected[month] = n("4148525");
    }
    expected[7] = n("6260373");
    for (int month = 8; month <= 12; month++) {
      expected[month] = n("6400775");
    }
    for (int month = 1; month <= 12; month++) {
      Withholding w = Withholding.builder(n("30000000"), YearMonth.of(2026, month))
          .mandatoryContributions(n("2700000"))
          .yearToDate(used)
          .calculate();
      assertEquals(expected[month], w.amount(), "month " + month);
      if (month == 7) {
        assertEquals(n("425460"), w.laborExemption(), "what is left of the 790 UVT");
      }
      used = w.yearToDate();
    }
    assertEquals(n("41375460"), used.laborExemption()); // 790 UVT of 2026
    assertEquals(n("41375460"), used.benefits());
  }

  @Test
  void byDefaultEachMonthGetsATwelfth() {
    Withholding w = pay("30000000").mandatoryContributions(n("2700000")).calculate();
    assertEquals(n("3447955"), w.laborExemption());
  }

  @Test
  void unknownYearsAreRefused() {
    assertThrows(IllegalArgumentException.class,
        () -> Withholding.builder(n("5000000"), YearMonth.of(2022, 12)).calculate());
    assertThrows(IllegalArgumentException.class,
        () -> Withholding.builder(n("5000000"), YearMonth.of(2027, 1)).calculate());
    assertThrows(IllegalArgumentException.class, () -> pay("-1"));
  }

  @Test
  void readableText() {
    String text = pay("7350000").mandatoryContributions(n("661500")).calculate().toString();
    assertTrue(text.contains("Base gravable"), text);
    assertTrue(text.contains("5.016.375"), text);
    assertTrue(text.contains("95,78"), text);
    assertTrue(text.contains("7.761"), text);
  }
}
