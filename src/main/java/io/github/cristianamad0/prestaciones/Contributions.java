package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The social security and payroll contributions of one worker for one month ("aportes a seguridad
 * social y parafiscales"), as they go into PILA.
 *
 * <p>It works out the two bases and every line:
 *
 * <ul>
 *   <li><b>IBC</b> for health, pensions and ARL: the salary of the days paid plus the variable
 *       salary of the month, plus what the non-salary payments exceed of 40 % of the whole pay (Ley
 *       1393 de 2010, art. 30). At least one minimum wage for 30 days, in proportion to the days, and
 *       at most 25 minimum wages. With an integral salary, 70 % of it.
 *   <li><b>Payroll base</b> for the family compensation fund, ICBF and SENA: the salary paid in the
 *       month, without the 40 % rule (70 % of an integral salary).
 *   <li><b>Health</b> 12,5 % and <b>pensions</b> 16 %, 4 % of each paid by the worker.
 *   <li><b>Fondo de Solidaridad Pensional</b>, paid by the worker: 1 % from 4 minimum wages, and up
 *       to 2 % from 16.
 *   <li><b>ARL</b> by risk class, <b>family compensation fund</b> 4 %, <b>ICBF</b> 3 % and
 *       <b>SENA</b> 2 %, paid by the employer.
 * </ul>
 *
 * <p>Employers exempted by art. 114-1 of the Estatuto Tributario (companies that file income tax,
 * and individuals with two or more workers) do not pay their 8,5 % of health, ICBF or SENA for
 * workers who earn less than 10 minimum wages: call {@link Builder#exemptEmployer()}.
 *
 * <p>The IBC is rounded up to the next peso and each PILA value up to the next multiple of 100
 * (Decreto 780 de 2016, art. 3.2.1.5, as modified by Decreto 1990 de 2016). The worker's part is
 * rounded half up to whole pesos; the employer pays the rest, rounding included.
 *
 * <pre>{@code
 * Contributions c = Contributions.builder(new BigDecimal("1750905"), YearMonth.of(2026, 9))
 *     .exemptEmployer()
 *     .calculate();
 * c.socialSecurityBase(); // 1750905
 * c.worker();             // 140072: 4 % health + 4 % pension, deducted from the pay
 * c.employer();           // 289528
 * c.total();              // 429600, what goes into PILA
 * System.out.println(c);  // table in Spanish
 * }</pre>
 *
 * <p>This version applies the rules of Ley 100 de 1993 to periods up to March 2027. Ley 2381 de 2024
 * changes the solidarity fund contributions from April 2027, so later periods are refused until the
 * library is updated. It does not handle part-time contributions by weeks or days, apprentices,
 * independent workers, or the novelties of a month (sick leave, maternity, vacations, unpaid leave),
 * which change the base of some subsystems; check them with a payroll professional.
 *
 * @param period the month of the contributions
 * @param days the days paid in the month, 1 to 30
 * @param socialSecurityBase the IBC of health, pensions, the solidarity fund and ARL
 * @param payrollBase the base of the family compensation fund, ICBF and SENA
 * @param exemptionApplied whether the art. 114-1 exemption was applied
 * @param items the lines, in PILA order; a subsystem with nothing to pay has no line
 * @param worker the sum of the worker's parts, deducted from the pay
 * @param employer the sum of the employer's parts
 * @param total the sum of the PILA values
 */
public record Contributions(
    YearMonth period,
    int days,
    BigDecimal socialSecurityBase,
    BigDecimal payrollBase,
    boolean exemptionApplied,
    List<Contribution> items,
    BigDecimal worker,
    BigDecimal employer,
    BigDecimal total) {

  /** The first month this version cannot handle: Ley 2381 de 2024 changes the solidarity fund. */
  static final YearMonth PENSION_REFORM = YearMonth.of(2027, 4);

  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
  private static final BigDecimal THIRTY = BigDecimal.valueOf(30);
  private static final BigDecimal SEVENTY_PERCENT = new BigDecimal("0.7");
  private static final BigDecimal FORTY_PERCENT = new BigDecimal("0.4");

  /**
   * Creates the contributions of a month.
   *
   * @param period the month
   * @param days the days paid
   * @param socialSecurityBase the IBC of health, pensions, the solidarity fund and ARL
   * @param payrollBase the base of the family compensation fund, ICBF and SENA
   * @param exemptionApplied whether the art. 114-1 exemption was applied
   * @param items the lines
   * @param worker the sum of the worker's parts
   * @param employer the sum of the employer's parts
   * @param total the sum of the PILA values
   */
  public Contributions {
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(socialSecurityBase, "socialSecurityBase");
    Objects.requireNonNull(payrollBase, "payrollBase");
    items = List.copyOf(items);
    Objects.requireNonNull(worker, "worker");
    Objects.requireNonNull(employer, "employer");
    Objects.requireNonNull(total, "total");
  }

  /**
   * Starts the contributions of a month.
   *
   * @param monthlySalary the monthly salary agreed in the contract, for 30 days, without transport
   *     allowance (which is never part of the bases)
   * @param period the month of the contributions
   * @return a builder
   */
  public static Builder builder(BigDecimal monthlySalary, YearMonth period) {
    return new Builder(monthlySalary, period);
  }

  /**
   * Returns the line of a subsystem, if there is something to pay to it.
   *
   * @param subsystem the subsystem
   * @return the line, or empty
   */
  public Optional<Contribution> item(Subsystem subsystem) {
    Objects.requireNonNull(subsystem, "subsystem");
    return items.stream().filter(i -> i.subsystem() == subsystem).findFirst();
  }

  /**
   * Returns the PILA value of a subsystem.
   *
   * @param subsystem the subsystem
   * @return the value, zero if there is nothing to pay to it
   */
  public BigDecimal amount(Subsystem subsystem) {
    return item(subsystem).map(Contribution::total).orElse(BigDecimal.ZERO);
  }

  /**
   * Returns the contributions as a plain-text table in Spanish, one line per subsystem.
   *
   * @return the table
   */
  @Override
  public String toString() {
    StringBuilder text = new StringBuilder();
    text.append("Aportes de ").append(period).append(" (").append(days).append(" días)\n");
    text.append("IBC salud, pensión y ARL: ").append(Money.format(socialSecurityBase)).append('\n');
    text.append("Base de parafiscales: ").append(Money.format(payrollBase)).append('\n');
    text.append(String.format("%-31s %12s %12s %12s%n", "", "Trabajador", "Empleador", "Total"));
    for (Contribution item : items) {
      text.append(String.format("%-31s %12s %12s %12s   %s%n",
          item.subsystem().label(),
          Money.format(item.worker()),
          Money.format(item.employer()),
          Money.format(item.total()),
          item.detail()));
    }
    text.append(String.format("%-31s %12s %12s %12s%n",
        "Total", Money.format(worker), Money.format(employer), Money.format(total)));
    return text.toString();
  }

  /** Collects the data of a month. Every setting is optional except the two in builder(). */
  public static final class Builder {

    private final BigDecimal monthlySalary;
    private final YearMonth period;
    private int days = 30;
    private BigDecimal variablePay = BigDecimal.ZERO;
    private BigDecimal nonSalaryPayments = BigDecimal.ZERO;
    private boolean integral;
    private RiskClass riskClass = RiskClass.I;
    private BigDecimal riskRate;
    private boolean exempt;
    private boolean pensioner;
    private WageParameters wages;

    private Builder(BigDecimal monthlySalary, YearMonth period) {
      this.monthlySalary = Money.amount(monthlySalary, "monthlySalary");
      this.period = Objects.requireNonNull(period, "period");
      if (monthlySalary.signum() == 0) {
        throw new IllegalArgumentException("monthlySalary must be positive");
      }
    }

    /**
     * Sets the days paid in the month: fewer than 30 when the worker started or left that month.
     * Every month counts 30 days in PILA, February too. Default: 30.
     *
     * @param days 1 to 30
     * @return this builder
     */
    public Builder days(int days) {
      if (days < 1 || days > 30) {
        throw new IllegalArgumentException("days must be between 1 and 30: " + days);
      }
      this.days = days;
      return this;
    }

    /**
     * Adds the variable salary paid this month: overtime, night and Sunday surcharges,
     * commissions. It goes into both bases as it is, not in proportion to the days.
     *
     * @param amount the amount paid this month
     * @return this builder
     */
    public Builder variablePay(BigDecimal amount) {
      this.variablePay = Money.amount(amount, "variablePay");
      return this;
    }

    /**
     * Adds the payments of the month agreed as non-salary (art. 128 CST), such as bonuses or
     * allowances that pay for the work. What they exceed of 40 % of the whole pay goes into the
     * IBC of health, pensions and ARL (Ley 1393 de 2010, art. 30), not into the payroll base.
     *
     * <p>Leave out the transport allowance and payments that by their nature do not pay for the
     * work (occasional gifts, tools, per diem to do the job): they are outside the 40 % rule
     * (Consejo de Estado, unification ruling of 9 December 2021).
     *
     * @param amount the non-salary payments of the month
     * @return this builder
     */
    public Builder nonSalaryPayments(BigDecimal amount) {
      this.nonSalaryPayments = Money.amount(amount, "nonSalaryPayments");
      return this;
    }

    /**
     * Marks the salary as integral (art. 132 CST): both bases are 70 % of it. It must be at least
     * 13 minimum wages.
     *
     * @return this builder
     */
    public Builder integralSalary() {
      this.integral = true;
      return this;
    }

    /**
     * Sets the occupational risk class of the worker's job. Default: class I.
     *
     * @param riskClass the class
     * @return this builder
     */
    public Builder riskClass(RiskClass riskClass) {
      this.riskClass = Objects.requireNonNull(riskClass, "riskClass");
      this.riskRate = null;
      return this;
    }

    /**
     * Sets the ARL rate the employer actually pays, when it is not the initial rate of the class.
     *
     * @param percent the rate as a percentage, for example 0.696; at most 8.7
     * @return this builder
     */
    public Builder occupationalRiskRate(BigDecimal percent) {
      Objects.requireNonNull(percent, "percent");
      if (percent.signum() <= 0 || percent.compareTo(new BigDecimal("8.7")) > 0) {
        throw new IllegalArgumentException("The ARL rate must be above 0 and at most 8.7 %: "
            + percent);
      }
      this.riskRate = percent;
      return this;
    }

    /**
     * Applies the exemption of art. 114-1 of the Estatuto Tributario: the employer does not pay
     * its 8,5 % of health, ICBF or SENA for workers who earn less than 10 minimum wages. It applies
     * to companies and other legal persons that file income tax, and to individuals who employ two
     * or more workers. The library checks the 10 minimum wages with the monthly salary plus the
     * variable salary of the month; the transport allowance and non-salary payments do not count.
     *
     * @return this builder
     */
    public Builder exemptEmployer() {
      this.exempt = true;
      return this;
    }

    /**
     * Marks the worker as already pensioned: no pension or solidarity fund contributions (Ley 100
     * de 1993, art. 17). Health and the rest still apply.
     *
     * @return this builder
     */
    public Builder pensioner() {
      this.pensioner = true;
      return this;
    }

    /**
     * Sets the minimum wage of the period's year, for years this version does not know yet.
     *
     * @param wages the values of the period's year
     * @return this builder
     */
    public Builder wageParameters(WageParameters wages) {
      this.wages = Objects.requireNonNull(wages, "wages");
      return this;
    }

    /**
     * Works out the contributions.
     *
     * @return the contributions
     * @throws IllegalArgumentException if the period is April 2027 or later, the year is unknown,
     *     the wage parameters are of another year, or an integral salary is below 13 minimum wages
     */
    public Contributions calculate() {
      if (!period.isBefore(PENSION_REFORM)) {
        throw new IllegalArgumentException(
            "prestaciones-colombia applies the contribution rules of Ley 100 de 1993 up to March"
                + " 2027; Ley 2381 de 2024 changes them from April 2027. Update the library.");
      }
      WageParameters w = wages != null ? wages : WageParameters.of(period.getYear());
      if (w.year() != period.getYear()) {
        throw new IllegalArgumentException(
            "The wage parameters are of " + w.year() + ", the period is " + period);
      }
      BigDecimal minimum = w.minimumWage();
      if (integral && monthlySalary.compareTo(w.integralSalaryMinimum()) < 0) {
        throw new IllegalArgumentException(
            "An integral salary must be at least 13 minimum wages ("
                + Money.format(w.integralSalaryMinimum()) + " in " + w.year() + "): "
                + Money.format(monthlySalary));
      }
      BigDecimal dayCount = BigDecimal.valueOf(days);

      // Everything is kept multiplied by 30 so it stays exact until the IBC is rounded up.
      BigDecimal salary30 = monthlySalary.multiply(dayCount).add(variablePay.multiply(THIRTY));
      BigDecimal nonSalary30 = nonSalaryPayments.multiply(THIRTY);
      BigDecimal factor = integral ? SEVENTY_PERCENT : BigDecimal.ONE;
      BigDecimal excess30 =
          nonSalary30.subtract(FORTY_PERCENT.multiply(salary30.add(nonSalary30))).max(BigDecimal.ZERO);
      BigDecimal raw30 = salary30.multiply(factor).add(excess30);
      BigDecimal floor30 = minimum.multiply(dayCount);
      BigDecimal cap30 = minimum.multiply(BigDecimal.valueOf(25)).multiply(THIRTY);
      BigDecimal ibc = raw30.max(floor30).min(cap30).divide(THIRTY, 0, RoundingMode.CEILING);
      BigDecimal payrollBase = salary30.multiply(factor).divide(THIRTY, 0, RoundingMode.CEILING);

      boolean exemptionApplied =
          exempt && monthlySalary.add(variablePay).compareTo(w.tenMinimumWages()) < 0;

      List<Contribution> items = new ArrayList<>();
      String ibcText = Money.format(ibc);
      if (exemptionApplied) {
        items.add(line(Subsystem.HEALTH, ibc, "4", "0",
            ibcText + " × 4 %; el empleador no paga su 8,5 % (art. 114-1 ET)"));
      } else {
        items.add(line(Subsystem.HEALTH, ibc, "4", "8.5",
            ibcText + " × 12,5 % (8,5 % empleador, 4 % trabajador)"));
      }
      if (!pensioner) {
        items.add(line(Subsystem.PENSION, ibc, "4", "12",
            ibcText + " × 16 % (12 % empleador, 4 % trabajador)"));
        // The fund looks at the monthly income: compare the IBC with k minimum wages for the days.
        BigDecimal ibc30 = ibc.multiply(THIRTY);
        BigDecimal minimumForDays = minimum.multiply(dayCount);
        if (ibc30.compareTo(minimumForDays.multiply(BigDecimal.valueOf(4))) >= 0) {
          BigDecimal extra = solidarityExtra(ibc30, minimumForDays);
          items.add(line(Subsystem.SOLIDARITY_FUND, ibc, "0.5", "0",
              ibcText + " × 0,5 % (ingreso de 4 SMMLV o más)"));
          BigDecimal subsistence = new BigDecimal("0.5").add(extra);
          items.add(line(Subsystem.SUBSISTENCE_FUND, ibc, subsistence.toPlainString(), "0",
              ibcText + " × " + percent(subsistence) + " %"
                  + (extra.signum() > 0 ? " (ingreso de 16 SMMLV o más)" : "")));
        }
      }
      BigDecimal arl = riskRate != null ? riskRate : riskClass.rate();
      items.add(line(Subsystem.OCCUPATIONAL_RISK, ibc, "0", arl.toPlainString(),
          ibcText + " × " + percent(arl) + " %"
              + (riskRate != null ? " (tarifa de la ARL)" : " (" + riskClass.label() + ")")));
      String payrollText = Money.format(payrollBase);
      items.add(line(Subsystem.FAMILY_COMPENSATION, payrollBase, "0", "4", payrollText + " × 4 %"));
      if (!exemptionApplied) {
        items.add(line(Subsystem.ICBF, payrollBase, "0", "3", payrollText + " × 3 %"));
        items.add(line(Subsystem.SENA, payrollBase, "0", "2", payrollText + " × 2 %"));
      }

      BigDecimal workerTotal = BigDecimal.ZERO;
      BigDecimal employerTotal = BigDecimal.ZERO;
      BigDecimal total = BigDecimal.ZERO;
      for (Contribution c : items) {
        workerTotal = workerTotal.add(c.worker());
        employerTotal = employerTotal.add(c.employer());
        total = total.add(c.total());
      }
      return new Contributions(period, days, ibc, payrollBase, exemptionApplied, items,
          workerTotal, employerTotal, total);
    }

    /**
     * The extra percentage for the subsistence subaccount (Ley 100 de 1993, art. 27, as modified
     * by Ley 797 de 2003): 0,2 % from 16 minimum wages, 0,4 % from 17, 0,6 % from 18, 0,8 % from
     * 19 up to 20 inclusive, and 1 % above 20.
     */
    private static BigDecimal solidarityExtra(BigDecimal ibc30, BigDecimal minimumForDays) {
      if (ibc30.compareTo(minimumForDays.multiply(BigDecimal.valueOf(20))) > 0) {
        return new BigDecimal("1.0");
      }
      int[] from = {19, 18, 17, 16};
      String[] extra = {"0.8", "0.6", "0.4", "0.2"};
      for (int i = 0; i < from.length; i++) {
        if (ibc30.compareTo(minimumForDays.multiply(BigDecimal.valueOf(from[i]))) >= 0) {
          return new BigDecimal(extra[i]);
        }
      }
      return BigDecimal.ZERO;
    }

    private static Contribution line(
        Subsystem subsystem, BigDecimal base, String workerRate, String employerRate, String detail) {
      BigDecimal w = new BigDecimal(workerRate);
      BigDecimal e = new BigDecimal(employerRate);
      BigDecimal exactTotal = base.multiply(w.add(e)).divide(HUNDRED);
      BigDecimal total = exactTotal.divide(HUNDRED, 0, RoundingMode.CEILING).multiply(HUNDRED);
      BigDecimal worker = base.multiply(w).divide(HUNDRED).setScale(0, RoundingMode.HALF_UP);
      return new Contribution(subsystem, base, w, e, worker, total.subtract(worker), total, detail);
    }

    private static String percent(BigDecimal value) {
      return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
  }
}
