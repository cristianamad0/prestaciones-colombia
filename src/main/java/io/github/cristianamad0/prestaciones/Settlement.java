package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The final settlement of an employment contract ("liquidación del contrato de trabajo").
 *
 * <p>It works out each period, base and formula:
 *
 * <ul>
 *   <li><b>Cesantías and their interest</b>, from 1 January of the last year (or the hire date, or
 *       {@link Builder#severanceFrom}) to the last day.
 *   <li><b>Prima de servicios</b>, from the start of the last semester (1 January or 1 July, or the
 *       hire date, or {@link Builder#serviceBonusFrom}) to the last day.
 *   <li><b>Vacations</b> earned during the whole contract and not taken, paid in money.
 *   <li><b>Unpaid salary</b> and transport allowance of the last days, if you say since when.
 *   <li><b>Dismissal compensation</b>, if the employer ended the contract without just cause.
 * </ul>
 *
 * <p>Unpaid leave and suspensions are subtracted from the days of each period (art. 53 CST). The
 * transport allowance is added to the base of cesantías and prima when the salary is at most two
 * minimum wages of the last year, and never to vacations. With an integral salary only vacations,
 * unpaid salary and the compensation apply.
 *
 * <pre>{@code
 * Settlement s = Settlement.builder(
 *         LocalDate.of(2025, 2, 3), LocalDate.of(2026, 9, 15), new BigDecimal("1750905"))
 *     .vacationDaysTaken(new BigDecimal("15"))
 *     .unpaidSalarySince(LocalDate.of(2026, 9, 1))
 *     .dismissedWithoutJustCause(Contract.indefinite())
 *     .calculate();
 * s.amount(Concept.SEVERANCE); // cesantías of 2026
 * s.total();
 * System.out.println(s);      // table in Spanish
 * }</pre>
 *
 * <p>This library computes amounts; it is not legal advice. Special cases (part-time work, domestic
 * workers paid by the day, agreements above the law, contracts with earlier unpaid periods) need a
 * labor professional.
 *
 * @param hireDate first day of work
 * @param endDate last day of work
 * @param monthlyTransportAllowance the transport allowance used in the bases, zero if none
 * @param items the lines of the settlement, in a fixed order
 * @param total the sum of all items
 */
public record Settlement(
    LocalDate hireDate,
    LocalDate endDate,
    BigDecimal monthlyTransportAllowance,
    List<SettlementItem> items,
    BigDecimal total) {

  /**
   * Creates a settlement.
   *
   * @param hireDate first day of work
   * @param endDate last day of work
   * @param monthlyTransportAllowance the transport allowance used in the bases
   * @param items the lines of the settlement
   * @param total the sum of all items
   */
  public Settlement {
    Objects.requireNonNull(hireDate, "hireDate");
    Objects.requireNonNull(endDate, "endDate");
    Objects.requireNonNull(monthlyTransportAllowance, "monthlyTransportAllowance");
    items = List.copyOf(items);
    Objects.requireNonNull(total, "total");
  }

  /**
   * Starts a settlement.
   *
   * @param hireDate first day of work
   * @param endDate last day of work; not before {@code hireDate}
   * @param monthlySalary the fixed monthly salary at the end, without transport allowance. If it
   *     changed in the last three months, pass the average of the period instead (art. 253 CST).
   * @return a builder
   */
  public static Builder builder(LocalDate hireDate, LocalDate endDate, BigDecimal monthlySalary) {
    return new Builder(hireDate, endDate, monthlySalary);
  }

  /**
   * Returns the item of a concept, if the settlement has it.
   *
   * @param concept the concept
   * @return the item, or empty
   */
  public Optional<SettlementItem> item(Concept concept) {
    Objects.requireNonNull(concept, "concept");
    return items.stream().filter(i -> i.concept() == concept).findFirst();
  }

  /**
   * Returns the amount of a concept.
   *
   * @param concept the concept
   * @return the amount, zero if the settlement does not have it
   */
  public BigDecimal amount(Concept concept) {
    return item(concept).map(SettlementItem::amount).orElse(BigDecimal.ZERO);
  }

  /**
   * Returns the settlement as a plain-text table in Spanish, one item per line.
   *
   * @return the table
   */
  @Override
  public String toString() {
    StringBuilder text = new StringBuilder();
    text.append("Liquidación ").append(hireDate).append(" a ").append(endDate).append('\n');
    for (SettlementItem item : items) {
      text.append(String.format("%-42s %14s   %s%n",
          item.concept().label(), Money.format(item.amount()), item.detail()));
    }
    text.append(String.format("%-42s %14s%n", "Total", Money.format(total)));
    return text.toString();
  }

  /** Collects the data of a settlement. Every setting is optional except the three in builder(). */
  public static final class Builder {

    private final LocalDate hireDate;
    private final LocalDate endDate;
    private final BigDecimal monthlySalary;
    private BigDecimal averageVariablePay = BigDecimal.ZERO;
    private BigDecimal averageVariablePayForVacation = BigDecimal.ZERO;
    private boolean integral;
    private BigDecimal transportAllowance;
    private WageParameters wages;
    private LocalDate severanceFrom;
    private LocalDate serviceBonusFrom;
    private BigDecimal vacationDaysTaken = BigDecimal.ZERO;
    private BigDecimal pendingVacationDays;
    private LocalDate unpaidSalarySince;
    private Contract dismissedContract;
    private final List<LocalDate[]> unpaidLeave = new ArrayList<>();

    private Builder(LocalDate hireDate, LocalDate endDate, BigDecimal monthlySalary) {
      this.hireDate = Objects.requireNonNull(hireDate, "hireDate");
      this.endDate = Objects.requireNonNull(endDate, "endDate");
      this.monthlySalary = Money.amount(monthlySalary, "monthlySalary");
      if (endDate.isBefore(hireDate)) {
        throw new IllegalArgumentException("The end " + endDate + " is before the hire " + hireDate);
      }
    }

    /**
     * Adds the monthly average of variable salary (overtime, night and Sunday surcharges,
     * commissions) to the base of cesantías, interest, prima and the compensation. Ignored with an
     * integral salary, which already pays for them.
     *
     * @param amount the monthly average of the period
     * @return this builder
     */
    public Builder averageVariablePay(BigDecimal amount) {
      this.averageVariablePay = Money.amount(amount, "averageVariablePay");
      return this;
    }

    /**
     * Adds variable salary to the base of vacations. Art. 192 CST leaves out overtime and work on
     * rest days, so pass only what counts, such as commissions. Default: zero.
     *
     * @param amount the monthly average for vacations
     * @return this builder
     */
    public Builder averageVariablePayForVacation(BigDecimal amount) {
      this.averageVariablePayForVacation = Money.amount(amount, "averageVariablePayForVacation");
      return this;
    }

    /**
     * Marks the salary as integral ("salario integral", art. 132 CST): no cesantías, interest,
     * prima or transport allowance; vacations and compensation on the whole salary.
     *
     * @return this builder
     */
    public Builder integralSalary() {
      this.integral = true;
      return this;
    }

    /**
     * Sets the monthly transport allowance instead of deciding it from the salary: for example
     * zero if the employer provides transport, or the connectivity allowance of remote work, which
     * counts the same way.
     *
     * @param amount the monthly allowance
     * @return this builder
     */
    public Builder transportAllowance(BigDecimal amount) {
      this.transportAllowance = Money.amount(amount, "transportAllowance");
      return this;
    }

    /**
     * Sets the minimum wage and transport allowance of the last year, for years this version does
     * not know yet.
     *
     * @param wages the values of the year the contract ends
     * @return this builder
     */
    public Builder wageParameters(WageParameters wages) {
      this.wages = Objects.requireNonNull(wages, "wages");
      return this;
    }

    /**
     * Sets the first day of cesantías not yet liquidated. Default: 1 January of the end year, or
     * the hire date if later. The same base applies to the whole period.
     *
     * @param date first day of the pending cesantías
     * @return this builder
     */
    public Builder severanceFrom(LocalDate date) {
      this.severanceFrom = Objects.requireNonNull(date, "date");
      return this;
    }

    /**
     * Sets the first day of prima not yet paid. Default: 1 January or 1 July of the end date's
     * semester, or the hire date if later.
     *
     * @param date first day of the pending prima
     * @return this builder
     */
    public Builder serviceBonusFrom(LocalDate date) {
      this.serviceBonusFrom = Objects.requireNonNull(date, "date");
      return this;
    }

    /**
     * Sets the business days of vacation taken (or already paid) during the whole contract.
     *
     * @param days business days, at most two decimals
     * @return this builder
     */
    public Builder vacationDaysTaken(BigDecimal days) {
      this.vacationDaysTaken = Money.amount(days, "vacationDaysTaken");
      this.pendingVacationDays = null;
      return this;
    }

    /**
     * Sets the pending business days of vacation directly, instead of working them out from the
     * days worked and the days taken.
     *
     * @param days pending business days, at most two decimals
     * @return this builder
     */
    public Builder pendingVacationDays(BigDecimal days) {
      this.pendingVacationDays = Money.amount(days, "pendingVacationDays");
      return this;
    }

    /**
     * Adds a period of unpaid leave or suspension, both ends included. Its days are subtracted from
     * cesantías, prima, vacations and unpaid salary wherever they overlap.
     *
     * @param from first day of the leave
     * @param to last day of the leave
     * @return this builder
     */
    public Builder unpaidLeave(LocalDate from, LocalDate to) {
      Objects.requireNonNull(from, "from");
      Objects.requireNonNull(to, "to");
      if (to.isBefore(from)) {
        throw new IllegalArgumentException("Leave ends " + to + " before it starts " + from);
      }
      unpaidLeave.add(new LocalDate[] {from, to});
      return this;
    }

    /**
     * Adds the salary (and transport allowance) of the last days, still unpaid.
     *
     * @param date first unpaid day, usually the 1st or 16th of the last month
     * @return this builder
     */
    public Builder unpaidSalarySince(LocalDate date) {
      this.unpaidSalarySince = Objects.requireNonNull(date, "date");
      return this;
    }

    /**
     * Adds the compensation for dismissal without just cause.
     *
     * @param contract the kind of contract
     * @return this builder
     */
    public Builder dismissedWithoutJustCause(Contract contract) {
      this.dismissedContract = Objects.requireNonNull(contract, "contract");
      return this;
    }

    /**
     * Calculates the settlement.
     *
     * @return the settlement
     * @throws IllegalArgumentException if a date is outside the contract, the integral salary is
     *     under thirteen minimum wages, or the minimum wage of the end year is needed and unknown
     */
    public Settlement calculate() {
      Optional<WageParameters> known =
          wages != null ? Optional.of(wages) : WageParameters.find(endDate.getYear());
      if (integral) {
        known.ifPresent(
            w -> {
              if (monthlySalary.compareTo(w.integralSalaryMinimum()) < 0) {
                throw new IllegalArgumentException(
                    "An integral salary must be at least 13 minimum wages ("
                        + Money.format(w.integralSalaryMinimum())
                        + " in "
                        + w.year()
                        + ")");
              }
            });
      }

      BigDecimal transport;
      if (integral) {
        transport = BigDecimal.ZERO;
      } else if (transportAllowance != null) {
        transport = transportAllowance;
      } else {
        WageParameters w = known.orElseGet(() -> WageParameters.of(endDate.getYear()));
        transport = w.hasTransportAllowance(monthlySalary) ? w.transportAllowance() : BigDecimal.ZERO;
      }
      BigDecimal salary = monthlySalary.add(integral ? BigDecimal.ZERO : averageVariablePay);
      BigDecimal benefitsBase = salary.add(transport);
      BigDecimal vacationBase =
          integral ? monthlySalary : monthlySalary.add(averageVariablePayForVacation);

      List<SettlementItem> items = new ArrayList<>();

      if (unpaidSalarySince != null) {
        LocalDate from = inside(unpaidSalarySince, "unpaidSalarySince");
        int days = workedDays(from, endDate);
        items.add(item(Concept.UNPAID_SALARY, from, days, monthlySalary,
            SocialBenefits.forDays(monthlySalary, days), "/ 30 × " + days + " días"));
        if (transport.signum() > 0) {
          items.add(item(Concept.UNPAID_TRANSPORT_ALLOWANCE, from, days, transport,
              SocialBenefits.forDays(transport, days), "/ 30 × " + days + " días"));
        }
      }

      if (!integral) {
        LocalDate from =
            severanceFrom != null
                ? inside(severanceFrom, "severanceFrom")
                : later(hireDate, LocalDate.of(endDate.getYear(), 1, 1));
        int days = workedDays(from, endDate);
        BigDecimal severance = SocialBenefits.severance(benefitsBase, days);
        items.add(item(Concept.SEVERANCE, from, days, benefitsBase, severance,
            "× " + days + " / 360"));
        items.add(new SettlementItem(Concept.SEVERANCE_INTEREST, from, endDate, days, severance,
            SocialBenefits.severanceInterest(severance, days),
            Money.format(severance) + " × " + days + " × 12 % / 360"));

        LocalDate semester =
            LocalDate.of(endDate.getYear(), endDate.getMonthValue() <= 6 ? 1 : 7, 1);
        LocalDate bonusFrom =
            serviceBonusFrom != null
                ? inside(serviceBonusFrom, "serviceBonusFrom")
                : later(hireDate, semester);
        int bonusDays = workedDays(bonusFrom, endDate);
        items.add(item(Concept.SERVICE_BONUS, bonusFrom, bonusDays, benefitsBase,
            SocialBenefits.serviceBonus(benefitsBase, bonusDays), "× " + bonusDays + " / 360"));
      }

      int workedDays = workedDays(hireDate, endDate);
      if (pendingVacationDays != null) {
        items.add(item(Concept.VACATION, hireDate, workedDays, vacationBase,
            SocialBenefits.pendingVacationPay(vacationBase, pendingVacationDays),
            "/ 30 × " + pendingVacationDays.toPlainString().replace('.', ',')
                + " días hábiles pendientes"));
      } else {
        BigDecimal earned = SocialBenefits.vacationDaysEarned(workedDays);
        items.add(item(Concept.VACATION, hireDate, workedDays, vacationBase,
            SocialBenefits.vacationPay(vacationBase, workedDays, vacationDaysTaken),
            "× (" + workedDays + " / 24 − " + vacationDaysTaken.toPlainString().replace('.', ',')
                + ") / 30; causados " + earned.toPlainString().replace('.', ',')
                + " días hábiles"));
      }

      if (dismissedContract != null) {
        DismissalCompensation compensation = compensation(salary, known);
        items.add(new SettlementItem(Concept.DISMISSAL_COMPENSATION, hireDate, endDate,
            compensation.serviceDays(), salary, compensation.amount(),
            Money.format(salary) + " / 30 × "
                + compensation.days().toPlainString().replace('.', ',') + " días ("
                + describe(compensation.rule()) + ")"));
      }

      BigDecimal total = BigDecimal.ZERO;
      for (SettlementItem item : items) {
        total = total.add(item.amount());
      }
      return new Settlement(hireDate, endDate, transport, items, total);
    }

    private DismissalCompensation compensation(BigDecimal salary, Optional<WageParameters> known) {
      boolean needsWages =
          dismissedContract instanceof Contract.Indefinite
              && hireDate.isAfter(DismissalCompensation.LEY_50_TRANSITION_HIRED_BY);
      WageParameters w =
          needsWages
              ? known.orElseGet(() -> WageParameters.of(endDate.getYear()))
              // The scale does not depend on the minimum wage here; any value works.
              : known.orElse(new WageParameters(endDate.getYear(), BigDecimal.ONE, BigDecimal.ZERO));
      return DismissalCompensation.calculate(dismissedContract, hireDate, endDate, salary, w);
    }

    private SettlementItem item(
        Concept concept, LocalDate from, int days, BigDecimal base, BigDecimal amount, String how) {
      return new SettlementItem(
          concept, from, endDate, days, base, amount, Money.format(base) + " " + how);
    }

    /** Days from a date to another with 30-day months, minus unpaid leave inside them. */
    private int workedDays(LocalDate from, LocalDate to) {
      int days = Days360.between(from, to);
      // Leaves may overlap each other; count each leave day once.
      List<LocalDate[]> merged = mergedLeave();
      for (LocalDate[] leave : merged) {
        days -= Days360.overlap(from, to, leave[0], leave[1]);
      }
      return Math.max(days, 0);
    }

    private List<LocalDate[]> mergedLeave() {
      List<LocalDate[]> sorted = new ArrayList<>(unpaidLeave);
      sorted.sort((a, b) -> a[0].compareTo(b[0]));
      List<LocalDate[]> merged = new ArrayList<>();
      for (LocalDate[] leave : sorted) {
        if (!merged.isEmpty() && !leave[0].isAfter(merged.get(merged.size() - 1)[1].plusDays(1))) {
          LocalDate[] last = merged.get(merged.size() - 1);
          if (leave[1].isAfter(last[1])) {
            last[1] = leave[1];
          }
        } else {
          merged.add(new LocalDate[] {leave[0], leave[1]});
        }
      }
      return merged;
    }

    private LocalDate inside(LocalDate date, String name) {
      if (date.isBefore(hireDate) || date.isAfter(endDate)) {
        throw new IllegalArgumentException(
            name + " " + date + " must be between " + hireDate + " and " + endDate);
      }
      return date;
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
      return a.isAfter(b) ? a : b;
    }

    private static String describe(DismissalCompensation.Rule rule) {
      switch (rule) {
        case INDEFINITE_UNDER_10_MINIMUM_WAGES:
          return "art. 64 CST, menos de 10 SMMLV";
        case INDEFINITE_10_MINIMUM_WAGES_OR_MORE:
          return "art. 64 CST, 10 SMMLV o más";
        case INDEFINITE_LEY_50_TRANSITION:
          return "transición de la Ley 789 de 2002, tabla de la Ley 50 de 1990";
        case FIXED_TERM:
          return "término fijo, tiempo que faltaba";
        case WORK_OR_LABOR:
        default:
          return "obra o labor, mínimo 15 días";
      }
    }
  }
}
