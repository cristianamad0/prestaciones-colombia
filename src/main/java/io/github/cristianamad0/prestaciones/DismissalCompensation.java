package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Compensation for dismissal without just cause ("indemnización por despido sin justa causa", art.
 * 64 CST as modified by art. 28 of Ley 789 de 2002; Ley 2466 de 2025 did not change the scale).
 *
 * <ul>
 *   <li><b>Indefinite contract, salary under 10 minimum wages:</b> 30 days of salary for the first
 *       year or fraction, plus 20 days for each following year and in proportion for a fraction.
 *   <li><b>Indefinite contract, salary of 10 minimum wages or more:</b> 20 days for the first year,
 *       plus 15 days for each following year and in proportion.
 *   <li><b>Indefinite contract of a worker hired on or before 27 December 1992:</b> workers who had
 *       10 or more years of service when Ley 789 came into force (27 December 2002) keep the scale
 *       of art. 6 of Ley 50 de 1990: 45 days for the first year plus 40 days for each following
 *       year.
 *   <li><b>Fixed term:</b> the salary of the time left until the agreed end of the term.
 *   <li><b>Specific work or task:</b> the salary of the time the work was still expected to last,
 *       never less than 15 days.
 * </ul>
 *
 * <p>Service time is counted with 30-day months ({@link Days360}), from the hire date to the last
 * day, both included. The salary is the monthly salary at the end, including the average of any
 * variable salary and without the transport allowance.
 *
 * <pre>{@code
 * DismissalCompensation c = DismissalCompensation.calculate(
 *     Contract.indefinite(),
 *     LocalDate.of(2023, 3, 1), LocalDate.of(2026, 8, 30),
 *     new BigDecimal("3000000"));
 * c.days();   // 80.00: 30 + 20 × 2.5 years
 * c.amount(); // 8000000
 * }</pre>
 *
 * @param rule the part of art. 64 that applies
 * @param serviceDays days from hire to end, with 30-day months
 * @param days days of salary owed, rounded to two decimals for display
 * @param amount the compensation in whole pesos
 */
public record DismissalCompensation(Rule rule, int serviceDays, BigDecimal days, BigDecimal amount) {

  /** Date Ley 789 de 2002 came into force (Diario Oficial 45.046). */
  public static final LocalDate LEY_789_IN_FORCE = LocalDate.of(2002, 12, 27);

  /** Hired on or before this date, a worker had 10 years of service on {@link #LEY_789_IN_FORCE}. */
  public static final LocalDate LEY_50_TRANSITION_HIRED_BY = LocalDate.of(1992, 12, 27);

  /** Shortest compensation of a contract for a specific work: 15 days. */
  public static final int WORK_OR_LABOR_MINIMUM_DAYS = 15;

  /** The part of art. 64 CST that applies. */
  public enum Rule {
    /** Indefinite contract, salary under 10 minimum wages: 30 days, then 20 per year. */
    INDEFINITE_UNDER_10_MINIMUM_WAGES,
    /** Indefinite contract, salary of 10 minimum wages or more: 20 days, then 15 per year. */
    INDEFINITE_10_MINIMUM_WAGES_OR_MORE,
    /** Indefinite contract, transition of Ley 789 de 2002: 45 days, then 40 per year. */
    INDEFINITE_LEY_50_TRANSITION,
    /** Fixed term: the salary of the time left in the term. */
    FIXED_TERM,
    /** Specific work or task: the time left, at least 15 days. */
    WORK_OR_LABOR
  }

  /**
   * Creates a result.
   *
   * @param rule the part of art. 64 that applies
   * @param serviceDays days from hire to end
   * @param days days of salary owed
   * @param amount the compensation
   */
  public DismissalCompensation {
    Objects.requireNonNull(rule, "rule");
    Objects.requireNonNull(days, "days");
    Objects.requireNonNull(amount, "amount");
  }

  /**
   * Calculates the compensation with the minimum wage of the year the contract ends.
   *
   * @param contract the kind of contract
   * @param hireDate first day of work
   * @param endDate last day of work
   * @param monthlySalary monthly salary at the end, with the average variable salary and without
   *     the transport allowance
   * @return the compensation
   * @throws IllegalArgumentException if the end is before the hire date, an amount is invalid, or
   *     this version does not know the minimum wage of the end year
   */
  public static DismissalCompensation calculate(
      Contract contract, LocalDate hireDate, LocalDate endDate, BigDecimal monthlySalary) {
    Objects.requireNonNull(endDate, "endDate");
    return calculate(
        contract, hireDate, endDate, monthlySalary, WageParameters.of(endDate.getYear()));
  }

  /**
   * Calculates the compensation with the minimum wage you give.
   *
   * @param contract the kind of contract
   * @param hireDate first day of work
   * @param endDate last day of work
   * @param monthlySalary monthly salary at the end, with the average variable salary and without
   *     the transport allowance
   * @param wages minimum wage of the year the contract ends, to apply the 10 minimum wages limit
   * @return the compensation
   * @throws IllegalArgumentException if the end is before the hire date or an amount is invalid
   */
  public static DismissalCompensation calculate(
      Contract contract,
      LocalDate hireDate,
      LocalDate endDate,
      BigDecimal monthlySalary,
      WageParameters wages) {
    Objects.requireNonNull(contract, "contract");
    Objects.requireNonNull(hireDate, "hireDate");
    Objects.requireNonNull(endDate, "endDate");
    Objects.requireNonNull(wages, "wages");
    Money.amount(monthlySalary, "monthlySalary");
    int serviceDays = Days360.between(hireDate, endDate);

    if (contract instanceof Contract.FixedTerm fixed) {
      int left =
          fixed.agreedEnd().isAfter(endDate)
              ? Days360.between(endDate.plusDays(1), fixed.agreedEnd())
              : 0;
      return byDays(Rule.FIXED_TERM, serviceDays, left, monthlySalary);
    }
    if (contract instanceof Contract.WorkOrLabor work) {
      int days = Math.max(work.remainingDays(), WORK_OR_LABOR_MINIMUM_DAYS);
      return byDays(Rule.WORK_OR_LABOR, serviceDays, days, monthlySalary);
    }

    Rule rule;
    int firstYear;
    int perYear;
    if (!hireDate.isAfter(LEY_50_TRANSITION_HIRED_BY)) {
      rule = Rule.INDEFINITE_LEY_50_TRANSITION;
      firstYear = 45;
      perYear = 40;
    } else if (monthlySalary.compareTo(wages.tenMinimumWages()) < 0) {
      rule = Rule.INDEFINITE_UNDER_10_MINIMUM_WAGES;
      firstYear = 30;
      perYear = 20;
    } else {
      rule = Rule.INDEFINITE_10_MINIMUM_WAGES_OR_MORE;
      firstYear = 20;
      perYear = 15;
    }
    // days owed = firstYear + perYear × (serviceDays − 360) / 360, so
    // amount = salary / 30 × days owed = salary × (firstYear × 360 + perYear × extra) / 10800.
    long extra = Math.max(0, serviceDays - 360);
    BigDecimal daysTimes360 = BigDecimal.valueOf(firstYear * 360L + perYear * extra);
    BigDecimal amount = Money.pesos(monthlySalary.multiply(daysTimes360), 10_800);
    BigDecimal days = daysTimes360.divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_UP);
    return new DismissalCompensation(rule, serviceDays, days, amount);
  }

  private static DismissalCompensation byDays(
      Rule rule, int serviceDays, int days, BigDecimal monthlySalary) {
    return new DismissalCompensation(
        rule,
        serviceDays,
        BigDecimal.valueOf(days).setScale(2),
        SocialBenefits.forDays(monthlySalary, days));
  }
}
