package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The income tax withheld from a worker's pay in one month ("retención en la fuente por
 * salarios"), with procedure 1 of art. 385 of the Estatuto Tributario.
 *
 * <p>It cleans the month's labour payments the way art. 388 ET orders, then applies the table of
 * art. 383 ET:
 *
 * <ol>
 *   <li><b>Non-taxable income</b>: the worker's mandatory health, pension and solidarity fund
 *       contributions (arts. 55 and 56 ET), and voluntary contributions to the individual savings
 *       pension regime up to 25 % of the labour income and 2.500 UVT a year (art. 55 ET).
 *   <li><b>Deductions</b> of art. 387 ET: dependants, 10 % of the gross labour income up to 32 UVT
 *       a month; prepaid health, up to 16 UVT a month; housing loan interest, up to 100 UVT a month.
 *   <li><b>Exempt savings</b>: voluntary pension funds, AFC and AVC accounts, together up to 30 % of
 *       the labour income and 3.800 UVT a year (arts. 126-1 and 126-4 ET).
 *   <li><b>25 % exempt labour income</b> (art. 206 num. 10 ET), worked out on what is left after the
 *       three steps above, up to 790 UVT a year (Ley 2277 de 2022).
 *   <li><b>General limit</b>: deductions and exempt income together cannot exceed 40 % of the income
 *       after step 1 (art. 388 ET), nor 1.340 UVT a year (art. 1.2.4.1.6 par. 3 of Decreto 1625 de
 *       2016, as modified by Decreto 2231 de 2023). When they do, the excess is taken first from
 *       the 25 %, then from the exempt savings and last from the deductions.
 * </ol>
 *
 * <p>The base is converted to UVT and placed in the table of art. 383 ET (DUR art. 1.2.4.1.17).
 * The amount withheld is rounded to the nearest peso (Decreto 2026 de 1983, art. 19); nothing is
 * rounded before that. The other amounts of the result are shown rounded to whole pesos.
 *
 * <pre>{@code
 * Withholding w = Withholding.builder(new BigDecimal("7350000"), YearMonth.of(2026, 3))
 *     .mandatoryContributions(new BigDecimal("661500"))
 *     .calculate();
 * w.taxableBase();     // 5016375
 * w.taxableBaseUvt();  // 95.78
 * w.amount();          // 7761: (5.016.375 - 95 UVT) x 19 %
 * System.out.println(w); // step by step, in Spanish
 * }</pre>
 *
 * <h2>Annual limits</h2>
 *
 * <p>Some limits are yearly: 790 UVT for the 25 %, 1.340 UVT for the general limit, 2.500 UVT for
 * voluntary pension contributions and 3.800 UVT for exempt savings. By default each month gets a
 * twelfth of them, which needs no history and never overspends the year. To use them as yearly
 * quotas instead, pass what earlier months of the year already used with {@link
 * Builder#yearToDate(YearToDate)}; each result returns the updated totals in {@link #yearToDate()}.
 *
 * <p>The DIAN reads that the 1.340 UVT limit belongs only to the annual return, not to withholding
 * (Concepto 011383 de 2024, its compilation of doctrine on Ley 2277 de 2022). Decreto 2231 de 2023
 * wrote it into the withholding rules, and this class follows the decree. To apply only the 40 %
 * limit call {@link Builder#fortyPercentLimitOnly()}.
 *
 * <p>This version knows the UVT of 2023 to 2026. It does not handle procedure 2, severance pay
 * ("cesantías"), pensions, workers without an employment contract or the 72 UVT per dependant of
 * art. 336 ET, which only applies in the annual return. A pending tax reform (proyecto de Ley de
 * Rescate Económico, 2026) would change the table and the limits; the library will follow the law
 * that is finally passed.
 *
 * @param period the month of the payments
 * @param uvt the UVT of the period's year
 * @param laborPayments the labour payments of the month
 * @param nonTaxableIncome mandatory and voluntary pension and health contributions that count
 * @param netIncome the labour payments minus the non-taxable income
 * @param deductions the art. 387 deductions that count, after the general limit
 * @param exemptSavings voluntary pension funds, AFC and AVC that count, after the general limit
 * @param laborExemption the 25 % exempt labour income that counts, after the general limit
 * @param benefitsLimit the most that deductions and exempt income could take this month
 * @param limited whether the general limit cut something
 * @param taxableBase the base placed in the table
 * @param amount the income tax to withhold, in whole pesos
 * @param yearToDate the annual quotas used up to and including this month
 */
public record Withholding(
    YearMonth period,
    BigDecimal uvt,
    BigDecimal laborPayments,
    BigDecimal nonTaxableIncome,
    BigDecimal netIncome,
    BigDecimal deductions,
    BigDecimal exemptSavings,
    BigDecimal laborExemption,
    BigDecimal benefitsLimit,
    boolean limited,
    BigDecimal taxableBase,
    BigDecimal amount,
    YearToDate yearToDate) {

  /** UVT fixed each year by DIAN resolution. */
  private static final Map<Integer, BigDecimal> UVT = Map.of(
      2023, new BigDecimal("42412"),   // Resolución 001264 de 2022
      2024, new BigDecimal("47065"),   // Resolución 000187 de 2023
      2025, new BigDecimal("49799"),   // Resolución 000193 de 2024
      2026, new BigDecimal("52374"));  // Resolución 000238 de 2025

  /** Art. 383 ET, as modified by Ley 2010 de 2019, art. 42: from, to (null: no end), rate, UVT. */
  private static final List<Band> TABLE = List.of(
      new Band(0, 95, "0", 0),
      new Band(95, 150, "0.19", 0),
      new Band(150, 360, "0.28", 10),
      new Band(360, 640, "0.33", 69),
      new Band(640, 945, "0.35", 162),
      new Band(945, 2300, "0.37", 268),
      new Band(2300, null, "0.39", 770));

  private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

  /**
   * Creates a result.
   *
   * @param period the month of the payments
   * @param uvt the UVT of the period's year
   * @param laborPayments the labour payments of the month
   * @param nonTaxableIncome the non-taxable income that counts
   * @param netIncome the labour payments minus the non-taxable income
   * @param deductions the deductions that count
   * @param exemptSavings the exempt savings that count
   * @param laborExemption the 25 % exempt labour income that counts
   * @param benefitsLimit the general limit of the month
   * @param limited whether the general limit cut something
   * @param taxableBase the base placed in the table
   * @param amount the income tax to withhold
   * @param yearToDate the annual quotas used up to and including this month
   */
  public Withholding {
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(uvt, "uvt");
    Objects.requireNonNull(laborPayments, "laborPayments");
    Objects.requireNonNull(nonTaxableIncome, "nonTaxableIncome");
    Objects.requireNonNull(netIncome, "netIncome");
    Objects.requireNonNull(deductions, "deductions");
    Objects.requireNonNull(exemptSavings, "exemptSavings");
    Objects.requireNonNull(laborExemption, "laborExemption");
    Objects.requireNonNull(benefitsLimit, "benefitsLimit");
    Objects.requireNonNull(taxableBase, "taxableBase");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(yearToDate, "yearToDate");
  }

  /**
   * Starts the withholding of a month.
   *
   * @param laborPayments everything paid to the worker in the month for the employment: salary,
   *     overtime and surcharges, commissions, bonuses, vacation pay, service bonus. Leave out
   *     severance pay ("cesantías") and its interest, which follow other rules
   * @param period the month of the payments
   * @return a builder
   */
  public static Builder builder(BigDecimal laborPayments, YearMonth period) {
    return new Builder(laborPayments, period);
  }

  /**
   * Returns the UVT of a year this version knows.
   *
   * @param year 2023 to 2026
   * @return the UVT in pesos
   * @throws IllegalArgumentException if this version does not know that year
   */
  public static BigDecimal uvt(int year) {
    BigDecimal value = UVT.get(year);
    if (value == null) {
      throw new IllegalArgumentException(
          "prestaciones-colombia knows the UVT and withholding rules of 2023 to 2026, not " + year
              + ". Update the library.");
    }
    return value;
  }

  /**
   * Returns the taxable base in UVT, rounded to two decimals, as it is usually shown.
   *
   * @return the base in UVT
   */
  public BigDecimal taxableBaseUvt() {
    return taxableBase.divide(uvt, 2, RoundingMode.HALF_UP);
  }

  /**
   * Returns the deductions and exempt income that counted this month.
   *
   * @return deductions plus exempt savings plus the 25 %
   */
  public BigDecimal benefits() {
    return deductions.add(exemptSavings).add(laborExemption);
  }

  /**
   * Returns the withholding as plain text in Spanish, step by step.
   *
   * @return the text
   */
  @Override
  public String toString() {
    StringBuilder text = new StringBuilder();
    text.append("Retención en la fuente de ").append(period)
        .append(" (procedimiento 1, UVT ").append(Money.format(uvt)).append(")\n");
    row(text, "Pagos laborales", laborPayments);
    row(text, "(-) Ingresos no constitutivos", nonTaxableIncome);
    row(text, "(=) Ingreso neto", netIncome);
    row(text, "(-) Deducciones art. 387", deductions);
    row(text, "(-) Pensiones voluntarias y AFC", exemptSavings);
    row(text, "(-) Renta exenta del 25 %", laborExemption);
    if (limited) {
      text.append("    Las deducciones y rentas exentas se limitaron a ")
          .append(Money.format(benefitsLimit)).append('\n');
    }
    row(text, "(=) Base gravable", taxableBase);
    text.append(String.format("%-34s %14s%n", "Base en UVT",
        taxableBaseUvt().toPlainString().replace('.', ',')));
    row(text, "Retención", amount);
    return text.toString();
  }

  private static void row(StringBuilder text, String label, BigDecimal value) {
    text.append(String.format("%-34s %14s%n", label, Money.format(value)));
  }

  /**
   * The annual quotas already used in earlier months of the same year, to apply the yearly limits
   * as quotas instead of a twelfth each month. Start the year with {@link #NONE}, then pass on the
   * {@link Withholding#yearToDate()} of each month to the next one.
   *
   * @param voluntaryPensionContributions voluntary contributions to the individual savings regime
   *     already taken as non-taxable (limit 2.500 UVT)
   * @param exemptSavings voluntary pension funds, AFC and AVC already taken as exempt (limit 3.800
   *     UVT)
   * @param laborExemption the 25 % exempt income already taken (limit 790 UVT)
   * @param benefits all deductions and exempt income already taken (limit 1.340 UVT)
   */
  public record YearToDate(
      BigDecimal voluntaryPensionContributions,
      BigDecimal exemptSavings,
      BigDecimal laborExemption,
      BigDecimal benefits) {

    /** Nothing used yet: the start of the year. */
    public static final YearToDate NONE =
        new YearToDate(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    /**
     * Creates the quotas used.
     *
     * @param voluntaryPensionContributions voluntary pension contributions already taken
     * @param exemptSavings exempt savings already taken
     * @param laborExemption the 25 % already taken
     * @param benefits all deductions and exempt income already taken
     */
    public YearToDate {
      Money.amount(voluntaryPensionContributions, "voluntaryPensionContributions");
      Money.amount(exemptSavings, "exemptSavings");
      Money.amount(laborExemption, "laborExemption");
      Money.amount(benefits, "benefits");
    }
  }

  /** Collects the data of a month. Every setting is optional except the two in builder(). */
  public static final class Builder {

    private final BigDecimal laborPayments;
    private final YearMonth period;
    private BigDecimal mandatory = BigDecimal.ZERO;
    private BigDecimal voluntaryPension = BigDecimal.ZERO;
    private BigDecimal housingInterest = BigDecimal.ZERO;
    private boolean dependent;
    private BigDecimal prepaidHealth = BigDecimal.ZERO;
    private BigDecimal savings = BigDecimal.ZERO;
    private YearToDate yearToDate;
    private boolean uvtCap = true;

    private Builder(BigDecimal laborPayments, YearMonth period) {
      this.laborPayments = Money.amount(laborPayments, "laborPayments");
      this.period = Objects.requireNonNull(period, "period");
    }

    /**
     * Sets the worker's mandatory contributions of the month: 4 % health, 4 % pension and the
     * solidarity fund, as deducted from the pay. They are non-taxable income (arts. 55 and 56 ET).
     *
     * @param amount the worker's part of the contributions
     * @return this builder
     */
    public Builder mandatoryContributions(BigDecimal amount) {
      this.mandatory = Money.amount(amount, "mandatoryContributions");
      return this;
    }

    /**
     * Takes the worker's mandatory contributions from a {@link Contributions} result: its {@link
     * Contributions#worker()} part.
     *
     * @param contributions the contributions of the month
     * @return this builder
     */
    public Builder contributions(Contributions contributions) {
      Objects.requireNonNull(contributions, "contributions");
      return mandatoryContributions(contributions.worker());
    }

    /**
     * Sets the worker's voluntary contributions to the mandatory pension fund of the individual
     * savings regime (RAIS). They are non-taxable up to 25 % of the month's labour payments and
     * 2.500 UVT a year (art. 55 ET); they do not count for the 40 % limit.
     *
     * @param amount the voluntary contributions of the month
     * @return this builder
     */
    public Builder voluntaryPensionContributions(BigDecimal amount) {
      this.voluntaryPension = Money.amount(amount, "voluntaryPensionContributions");
      return this;
    }

    /**
     * Sets the interest (or monetary correction) paid in the month on a loan to buy the worker's
     * home, or the financial cost of a housing leasing. Up to 100 UVT a month (art. 387 ET).
     *
     * @param amount the interest of the month
     * @return this builder
     */
    public Builder housingInterest(BigDecimal amount) {
      this.housingInterest = Money.amount(amount, "housingInterest");
      return this;
    }

    /**
     * Marks that the worker has at least one economic dependant and has certified it to the
     * employer: 10 % of the month's labour payments, up to 32 UVT a month (art. 387 ET). It is one
     * deduction whatever the number of dependants.
     *
     * @return this builder
     */
    public Builder dependent() {
      this.dependent = true;
      return this;
    }

    /**
     * Sets the prepaid health plan or health insurance paid in the month for the worker and the
     * family. Up to 16 UVT a month (art. 387 ET).
     *
     * @param amount the payments of the month
     * @return this builder
     */
    public Builder prepaidHealth(BigDecimal amount) {
      this.prepaidHealth = Money.amount(amount, "prepaidHealth");
      return this;
    }

    /**
     * Sets the month's deposits to voluntary pension funds, AFC and AVC accounts made through the
     * employer. They are exempt together up to 30 % of the month's labour payments and 3.800 UVT a
     * year (arts. 126-1 and 126-4 ET).
     *
     * @param amount the deposits of the month
     * @return this builder
     */
    public Builder voluntarySavings(BigDecimal amount) {
      this.savings = Money.amount(amount, "voluntarySavings");
      return this;
    }

    /**
     * Applies the yearly limits as quotas for the whole year, discounting what earlier months of
     * the same year already used. Without this, each month gets a twelfth of each yearly limit.
     *
     * @param used the quotas used before this month; {@link YearToDate#NONE} in January
     * @return this builder
     */
    public Builder yearToDate(YearToDate used) {
      this.yearToDate = Objects.requireNonNull(used, "used");
      return this;
    }

    /**
     * Applies only the 40 % limit of art. 388 ET to deductions and exempt income, without the
     * 1.340 UVT a year, as the DIAN reads it in Concepto 011383 de 2024.
     *
     * @return this builder
     */
    public Builder fortyPercentLimitOnly() {
      this.uvtCap = false;
      return this;
    }

    /**
     * Works out the withholding.
     *
     * @return the withholding
     * @throws IllegalArgumentException if this version does not know the period's year
     */
    public Withholding calculate() {
      BigDecimal u = uvt(period.getYear());
      boolean cumulative = yearToDate != null;
      YearToDate used = cumulative ? yearToDate : YearToDate.NONE;

      // Everything is kept multiplied by 12, so a twelfth of a yearly limit stays exact.
      BigDecimal pay = laborPayments.multiply(TWELVE);
      BigDecimal raisCap = cap(u, 2500, used.voluntaryPensionContributions(), cumulative);
      BigDecimal raisTaken = min(voluntaryPension.multiply(TWELVE), percent(pay, "0.25"), raisCap);
      BigDecimal nonTaxable = mandatory.multiply(TWELVE).add(raisTaken);
      BigDecimal net = pay.subtract(nonTaxable).max(BigDecimal.ZERO);

      BigDecimal deductions = housingInterest.multiply(TWELVE).min(uvts(u, 100))
          .add(prepaidHealth.multiply(TWELVE).min(uvts(u, 16)));
      if (dependent) {
        deductions = deductions.add(percent(pay, "0.10").min(uvts(u, 32)));
      }
      BigDecimal exemptSavings = min(savings.multiply(TWELVE), percent(pay, "0.30"),
          cap(u, 3800, used.exemptSavings(), cumulative));
      BigDecimal rest = net.subtract(deductions).subtract(exemptSavings).max(BigDecimal.ZERO);
      BigDecimal exemption =
          percent(rest, "0.25").min(cap(u, 790, used.laborExemption(), cumulative));

      BigDecimal limit = percent(net, "0.40");
      if (uvtCap) {
        limit = limit.min(cap(u, 1340, used.benefits(), cumulative));
      }
      BigDecimal excess = deductions.add(exemptSavings).add(exemption).subtract(limit);
      boolean limited = excess.signum() > 0;
      if (limited) {
        BigDecimal cut = excess.min(exemption);
        exemption = exemption.subtract(cut);
        excess = excess.subtract(cut);
        cut = excess.min(exemptSavings);
        exemptSavings = exemptSavings.subtract(cut);
        excess = excess.subtract(cut);
        deductions = deductions.subtract(excess.min(deductions));
      }
      BigDecimal base =
          net.subtract(deductions).subtract(exemptSavings).subtract(exemption).max(BigDecimal.ZERO);

      BigDecimal tax = BigDecimal.ZERO;
      for (Band band : TABLE) {
        BigDecimal from = uvts(u, band.from());
        if (base.compareTo(from) > 0
            && (band.to() == null || base.compareTo(uvts(u, band.to())) <= 0)) {
          tax = base.subtract(from).multiply(band.rate()).add(uvts(u, band.fixed()));
        }
      }

      BigDecimal benefits = deductions.add(exemptSavings).add(exemption);
      YearToDate updated = new YearToDate(
          used.voluntaryPensionContributions().add(pesos(raisTaken)),
          used.exemptSavings().add(pesos(exemptSavings)),
          used.laborExemption().add(pesos(exemption)),
          used.benefits().add(pesos(benefits)));
      return new Withholding(period, u, laborPayments, pesos(nonTaxable), pesos(net),
          pesos(deductions), pesos(exemptSavings), pesos(exemption), pesos(limit), limited,
          pesos(base), pesos(tax), updated);
    }

    /** A yearly limit, times 12: a twelfth of it each month, or what is left of the year. */
    private static BigDecimal cap(BigDecimal u, int annualUvt, BigDecimal used, boolean cumulative) {
      BigDecimal annual = u.multiply(BigDecimal.valueOf(annualUvt));
      if (!cumulative) {
        return annual; // a twelfth of it, times 12
      }
      return annual.subtract(used).max(BigDecimal.ZERO).multiply(TWELVE);
    }

    /** A number of UVT, times 12. */
    private static BigDecimal uvts(BigDecimal u, int count) {
      return u.multiply(BigDecimal.valueOf(count)).multiply(TWELVE);
    }

    private static BigDecimal percent(BigDecimal value, String rate) {
      return value.multiply(new BigDecimal(rate));
    }

    private static BigDecimal min(BigDecimal a, BigDecimal b, BigDecimal c) {
      return a.min(b).min(c);
    }

    /** Back from times 12 to whole pesos, half up. */
    private static BigDecimal pesos(BigDecimal times12) {
      return Money.pesos(times12, 12);
    }
  }

  /** A row of the table of art. 383 ET. */
  private record Band(int from, Integer to, BigDecimal rate, int fixed) {

    Band(int from, Integer to, String rate, int fixed) {
      this(from, to, new BigDecimal(rate), fixed);
    }
  }
}
