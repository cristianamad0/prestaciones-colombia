package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * One line of a monthly contributions return.
 *
 * <p>{@code total} is the value that goes into PILA: base × (worker rate + employer rate), rounded
 * up to the next multiple of 100 (Decreto 780 de 2016, art. 3.2.1.5). {@code worker} is what is
 * deducted from the worker's pay: base × worker rate, rounded half up to whole pesos. The employer
 * pays the rest, including the rounding.
 *
 * @param subsystem the subsystem
 * @param base the base in pesos: the IBC for health, pensions, the solidarity fund and ARL, the
 *     payroll base for the family compensation fund, ICBF and SENA
 * @param workerRate the worker's rate, as a percentage (4 for 4 %)
 * @param employerRate the employer's rate, as a percentage
 * @param worker what the worker pays, deducted from the pay
 * @param employer what the employer pays
 * @param total the PILA value, {@code worker + employer}
 * @param detail how it was worked out, in Spanish
 */
public record Contribution(
    Subsystem subsystem,
    BigDecimal base,
    BigDecimal workerRate,
    BigDecimal employerRate,
    BigDecimal worker,
    BigDecimal employer,
    BigDecimal total,
    String detail) {

  /**
   * Creates a line.
   *
   * @param subsystem the subsystem
   * @param base the base in pesos
   * @param workerRate the worker's rate, as a percentage
   * @param employerRate the employer's rate, as a percentage
   * @param worker what the worker pays
   * @param employer what the employer pays
   * @param total the PILA value
   * @param detail how it was worked out
   */
  public Contribution {
    Objects.requireNonNull(subsystem, "subsystem");
    Objects.requireNonNull(base, "base");
    Objects.requireNonNull(workerRate, "workerRate");
    Objects.requireNonNull(employerRate, "employerRate");
    Objects.requireNonNull(worker, "worker");
    Objects.requireNonNull(employer, "employer");
    Objects.requireNonNull(total, "total");
    Objects.requireNonNull(detail, "detail");
  }

  /**
   * Returns the whole rate of the line, worker and employer together.
   *
   * @return for example 12.5 for health
   */
  public BigDecimal rate() {
    return workerRate.add(employerRate);
  }
}
