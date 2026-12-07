package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The formulas of the Colombian social benefits ("prestaciones sociales"), one at a time.
 *
 * <p>Days are counted with 30-day months ({@link Days360}). Every result is rounded half up to whole
 * pesos at the end, without rounding in between. To liquidate a whole contract use {@link
 * Settlement}, which picks the periods and bases for you.
 *
 * <table>
 *   <caption>Formulas</caption>
 *   <tr><th>Benefit</th><th>Formula</th><th>Base</th></tr>
 *   <tr><td>Cesantías (art. 249 CST)</td><td>base × days / 360</td>
 *       <td>salary + average variable pay + transport allowance</td></tr>
 *   <tr><td>Intereses sobre cesantías (Ley 52 de 1975)</td><td>cesantías × days × 12 % / 360</td>
 *       <td>the cesantías of the same period</td></tr>
 *   <tr><td>Prima de servicios (art. 306 CST)</td><td>base × days / 360</td>
 *       <td>same base as cesantías; days of the semester</td></tr>
 *   <tr><td>Vacaciones compensadas (arts. 186 and 189 CST)</td><td>salary × days / 720</td>
 *       <td>salary without transport allowance (art. 192 CST)</td></tr>
 * </table>
 *
 * <pre>{@code
 * BigDecimal base = new BigDecimal("2000000"); // 1.750.905 + 249.095 of transport allowance
 * BigDecimal cesantias = SocialBenefits.severance(base, 360);            // 2000000
 * SocialBenefits.severanceInterest(cesantias, 360);                      // 240000
 * SocialBenefits.serviceBonus(base, 180);                                // 1000000
 * SocialBenefits.vacationPay(new BigDecimal("1750905"), 360);            // 875453
 * }</pre>
 */
public final class SocialBenefits {

  /** Yearly rate of the interest on cesantías: 12 %. */
  public static final BigDecimal SEVERANCE_INTEREST_RATE = new BigDecimal("0.12");

  /** Business days of vacation per year of service: 15 (art. 186 CST). */
  public static final int VACATION_DAYS_PER_YEAR = 15;

  private static final BigDecimal TWENTY_FOUR = BigDecimal.valueOf(24);

  private SocialBenefits() {}

  /**
   * Cesantías ("auxilio de cesantía"): one month of salary per year worked, in proportion to the
   * days.
   *
   * @param monthlyBase salary + average variable pay + transport allowance, if the worker has it
   * @param days days worked in the period, with 30-day months
   * @return base × days / 360, in whole pesos
   */
  public static BigDecimal severance(BigDecimal monthlyBase, int days) {
    Money.amount(monthlyBase, "monthlyBase");
    Money.days(days, "days");
    return Money.pesos(monthlyBase.multiply(BigDecimal.valueOf(days)), 360);
  }

  /**
   * Interest on cesantías: 12 % a year on the cesantías of the period, in proportion to the days.
   *
   * @param severance the cesantías of the same period
   * @param days the days of that period
   * @return cesantías × days × 12 % / 360, in whole pesos
   */
  public static BigDecimal severanceInterest(BigDecimal severance, int days) {
    Money.amount(severance, "severance");
    Money.days(days, "days");
    return Money.pesos(severance.multiply(BigDecimal.valueOf(days * 12L)), 36_000);
  }

  /**
   * Prima de servicios: 30 days of salary per year, paid by semester (half by 30 June, half by 20
   * December), in proportion to the days worked in the semester.
   *
   * @param monthlyBase salary + average variable pay + transport allowance, if the worker has it
   * @param days days worked in the semester, with 30-day months (at most 180 for one semester)
   * @return base × days / 360, in whole pesos
   */
  public static BigDecimal serviceBonus(BigDecimal monthlyBase, int days) {
    Money.amount(monthlyBase, "monthlyBase");
    Money.days(days, "days");
    return Money.pesos(monthlyBase.multiply(BigDecimal.valueOf(days)), 360);
  }

  /**
   * Business days of vacation earned by some days of work: 15 per 360.
   *
   * @param workedDays days worked, with 30-day months
   * @return workedDays × 15 / 360, rounded half up to two decimals (for display)
   */
  public static BigDecimal vacationDaysEarned(int workedDays) {
    Money.days(workedDays, "workedDays");
    return BigDecimal.valueOf(workedDays).divide(TWENTY_FOUR, 2, RoundingMode.HALF_UP);
  }

  /**
   * Money for vacations not taken, earned by some days of work.
   *
   * @param monthlySalary the salary for vacations: no transport allowance, overtime or Sunday work
   * @param workedDays days worked, with 30-day months
   * @return salary × days / 720, in whole pesos
   */
  public static BigDecimal vacationPay(BigDecimal monthlySalary, int workedDays) {
    return vacationPay(monthlySalary, workedDays, BigDecimal.ZERO);
  }

  /**
   * Money for vacations not taken, after subtracting the business days already taken.
   *
   * @param monthlySalary the salary for vacations: no transport allowance, overtime or Sunday work
   * @param workedDays days worked, with 30-day months
   * @param daysTaken business days of vacation already taken or paid; at most two decimals
   * @return salary × (workedDays / 24 − daysTaken) / 30, in whole pesos; zero if the worker took
   *     more than they earned
   */
  public static BigDecimal vacationPay(
      BigDecimal monthlySalary, int workedDays, BigDecimal daysTaken) {
    Money.amount(monthlySalary, "monthlySalary");
    Money.days(workedDays, "workedDays");
    Money.amount(daysTaken, "daysTaken");
    // salary × (workedDays / 24 − taken) / 30 = salary × (workedDays − 24 × taken) / 720
    BigDecimal pendingTimes24 = BigDecimal.valueOf(workedDays).subtract(daysTaken.multiply(TWENTY_FOUR));
    if (pendingTimes24.signum() <= 0) {
      return BigDecimal.ZERO;
    }
    return Money.pesos(monthlySalary.multiply(pendingTimes24), 720);
  }

  /**
   * Money for a known number of pending vacation days.
   *
   * @param monthlySalary the salary for vacations
   * @param pendingDays business days of vacation pending; at most two decimals
   * @return salary × days / 30, in whole pesos
   */
  public static BigDecimal pendingVacationPay(BigDecimal monthlySalary, BigDecimal pendingDays) {
    Money.amount(monthlySalary, "monthlySalary");
    Money.amount(pendingDays, "pendingDays");
    return Money.pesos(monthlySalary.multiply(pendingDays), 30);
  }

  /**
   * Salary of some days: monthly salary / 30 × days.
   *
   * @param monthlyAmount a monthly amount, such as the salary or the transport allowance
   * @param days the days, with 30-day months
   * @return amount × days / 30, in whole pesos
   */
  public static BigDecimal forDays(BigDecimal monthlyAmount, int days) {
    Money.amount(monthlyAmount, "monthlyAmount");
    Money.days(days, "days");
    return Money.pesos(monthlyAmount.multiply(BigDecimal.valueOf(days)), 30);
  }
}
