package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * What an employer sets aside each month for the social benefits of one worker ("provisiones").
 *
 * <ul>
 *   <li>Cesantías: 8,33 % of the base (one month per year).
 *   <li>Interest on cesantías: 1 % of the base (12 % a year on one month).
 *   <li>Prima de servicios: 8,33 % of the base.
 *   <li>Vacations: 4,17 % of the salary, without transport allowance (15 days per year).
 * </ul>
 *
 * <p>The base is the salary plus the average variable pay plus the transport allowance, if the
 * worker has it. An integral salary only provisions vacations, on the whole salary.
 *
 * <pre>{@code
 * Provisions p = Provisions.monthly(new BigDecimal("1750905"), 2026);
 * p.severance();        // 166667: (1.750.905 + 249.095) / 12
 * p.severanceInterest(); // 20000
 * p.serviceBonus();     // 166667
 * p.vacation();         // 72954: 1.750.905 / 24
 * p.total();            // 426288
 * }</pre>
 *
 * @param severance cesantías of one month
 * @param severanceInterest interest on cesantías of one month
 * @param serviceBonus prima de servicios of one month
 * @param vacation vacations of one month
 * @param total the four together
 */
public record Provisions(
    BigDecimal severance,
    BigDecimal severanceInterest,
    BigDecimal serviceBonus,
    BigDecimal vacation,
    BigDecimal total) {

  /**
   * Creates the provisions.
   *
   * @param severance cesantías of one month
   * @param severanceInterest interest on cesantías of one month
   * @param serviceBonus prima de servicios of one month
   * @param vacation vacations of one month
   * @param total the four together
   */
  public Provisions {
    Objects.requireNonNull(severance, "severance");
    Objects.requireNonNull(severanceInterest, "severanceInterest");
    Objects.requireNonNull(serviceBonus, "serviceBonus");
    Objects.requireNonNull(vacation, "vacation");
    Objects.requireNonNull(total, "total");
  }

  /**
   * Monthly provisions of a fixed salary, adding the transport allowance of that year if the salary
   * has the right to it.
   *
   * @param monthlySalary the monthly salary
   * @param year the year, to look up the transport allowance
   * @return the provisions
   * @throws IllegalArgumentException if this version does not know that year
   */
  public static Provisions monthly(BigDecimal monthlySalary, int year) {
    WageParameters wages = WageParameters.of(year);
    Money.amount(monthlySalary, "monthlySalary");
    BigDecimal transport =
        wages.hasTransportAllowance(monthlySalary) ? wages.transportAllowance() : BigDecimal.ZERO;
    return monthly(monthlySalary, BigDecimal.ZERO, transport);
  }

  /**
   * Monthly provisions with every part of the base given.
   *
   * @param monthlySalary the monthly salary
   * @param averageVariablePay average monthly variable salary (overtime, surcharges, commissions)
   * @param transportAllowance the monthly transport (or connectivity) allowance, zero if none
   * @return the provisions
   */
  public static Provisions monthly(
      BigDecimal monthlySalary, BigDecimal averageVariablePay, BigDecimal transportAllowance) {
    Money.amount(monthlySalary, "monthlySalary");
    Money.amount(averageVariablePay, "averageVariablePay");
    Money.amount(transportAllowance, "transportAllowance");
    BigDecimal base = monthlySalary.add(averageVariablePay).add(transportAllowance);
    BigDecimal severance = Money.pesos(base, 12);
    BigDecimal interest = Money.pesos(base, 100);
    BigDecimal bonus = Money.pesos(base, 12);
    BigDecimal vacation = Money.pesos(monthlySalary, 24);
    return new Provisions(
        severance, interest, bonus, vacation, severance.add(interest).add(bonus).add(vacation));
  }

  /**
   * Monthly provisions of an integral salary: vacations only, since the salary already includes
   * the other benefits (art. 132 CST).
   *
   * @param monthlySalary the whole integral salary
   * @return the provisions
   */
  public static Provisions integralSalary(BigDecimal monthlySalary) {
    Money.amount(monthlySalary, "monthlySalary");
    BigDecimal vacation = Money.pesos(monthlySalary, 24);
    return new Provisions(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, vacation, vacation);
  }
}
