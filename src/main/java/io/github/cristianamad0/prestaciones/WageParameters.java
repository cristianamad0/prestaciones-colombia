package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The legal monthly minimum wage (SMMLV) and the transport allowance ("auxilio de transporte") of
 * one year, as fixed each December by government decree.
 *
 * <p>This version knows 2018 to 2026. For a year it does not know yet, build the values yourself
 * with the {@linkplain #WageParameters(int, BigDecimal, BigDecimal) constructor} and pass them to
 * {@link Settlement.Builder#wageParameters(WageParameters)}; a new version of the library adds each
 * year once its decrees are out.
 *
 * <pre>{@code
 * WageParameters p2026 = WageParameters.of(2026);
 * p2026.minimumWage();              // 1750905
 * p2026.transportAllowance();       // 249095
 * p2026.transportAllowanceLimit();  // 3501810: two minimum wages
 * }</pre>
 *
 * @param year the year the values apply to
 * @param minimumWage the monthly minimum wage in pesos
 * @param transportAllowance the monthly transport allowance in pesos
 */
public record WageParameters(int year, BigDecimal minimumWage, BigDecimal transportAllowance) {

  private static final BigDecimal TWO = BigDecimal.valueOf(2);
  private static final BigDecimal TEN = BigDecimal.TEN;
  private static final BigDecimal THIRTEEN = BigDecimal.valueOf(13);

  /** Decreed values: year, minimum wage, transport allowance. */
  private static final NavigableMap<Integer, WageParameters> KNOWN = new TreeMap<>();

  static {
    add(2018, "781242", "88211");
    add(2019, "828116", "97032");
    add(2020, "877803", "102854");
    add(2021, "908526", "106454");
    add(2022, "1000000", "117172");
    add(2023, "1160000", "140606");
    add(2024, "1300000", "162000");
    add(2025, "1423500", "200000");
    add(2026, "1750905", "249095");
  }

  /**
   * Creates the values of a year.
   *
   * @param year the year the values apply to
   * @param minimumWage the monthly minimum wage in pesos; positive
   * @param transportAllowance the monthly transport allowance in pesos; zero or positive
   */
  public WageParameters {
    Objects.requireNonNull(minimumWage, "minimumWage");
    Objects.requireNonNull(transportAllowance, "transportAllowance");
    if (minimumWage.signum() <= 0) {
      throw new IllegalArgumentException("minimumWage must be positive");
    }
    if (transportAllowance.signum() < 0) {
      throw new IllegalArgumentException("transportAllowance must not be negative");
    }
  }

  private static void add(int year, String minimumWage, String transportAllowance) {
    KNOWN.put(
        year,
        new WageParameters(year, new BigDecimal(minimumWage), new BigDecimal(transportAllowance)));
  }

  /**
   * Returns the decreed values of a year.
   *
   * @param year the year
   * @return the values
   * @throws IllegalArgumentException if this version does not know that year
   */
  public static WageParameters of(int year) {
    return find(year)
        .orElseThrow(
            () ->
                new IllegalArgumentException(
                    "prestaciones-colombia does not know the minimum wage of "
                        + year
                        + " (it knows "
                        + firstKnownYear()
                        + " to "
                        + lastKnownYear()
                        + "). Update the library or pass new WageParameters("
                        + year
                        + ", minimumWage, transportAllowance)."));
  }

  /**
   * Returns the decreed values of a year, if this version knows them.
   *
   * @param year the year
   * @return the values, or empty
   */
  public static Optional<WageParameters> find(int year) {
    return Optional.ofNullable(KNOWN.get(year));
  }

  /**
   * Returns the first year this version knows.
   *
   * @return 2018
   */
  public static int firstKnownYear() {
    return KNOWN.firstKey();
  }

  /**
   * Returns the last year this version knows.
   *
   * @return the latest decreed year included, 2026 in this version
   */
  public static int lastKnownYear() {
    return KNOWN.lastKey();
  }

  /**
   * Returns the highest monthly salary that still has a right to the transport allowance: two
   * minimum wages (Ley 15 de 1959 and the yearly decree). A salary equal to the limit has the right.
   *
   * @return two minimum wages
   */
  public BigDecimal transportAllowanceLimit() {
    return minimumWage.multiply(TWO);
  }

  /**
   * Tells whether a monthly salary has a right to the transport allowance.
   *
   * @param monthlySalary the fixed monthly salary, without overtime or surcharges
   * @return true up to two minimum wages, inclusive
   */
  public boolean hasTransportAllowance(BigDecimal monthlySalary) {
    Objects.requireNonNull(monthlySalary, "monthlySalary");
    return monthlySalary.compareTo(transportAllowanceLimit()) <= 0;
  }

  /**
   * Returns ten minimum wages: from this salary on, the dismissal compensation of an indefinite
   * contract uses the lower scale of art. 64 CST (20 days, then 15 per year).
   *
   * @return ten minimum wages
   */
  public BigDecimal tenMinimumWages() {
    return minimumWage.multiply(TEN);
  }

  /**
   * Returns the lowest integral salary ("salario integral", art. 132 CST): ten minimum wages plus a
   * benefits factor of at least 30 %, that is thirteen minimum wages.
   *
   * @return thirteen minimum wages
   */
  public BigDecimal integralSalaryMinimum() {
    return minimumWage.multiply(THIRTEEN);
  }
}
