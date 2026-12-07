package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;

/**
 * The five occupational risk classes and their initial contribution rate (Decreto 1772 de 1994,
 * art. 13, compiled in art. 2.2.4.3.5 of Decreto 1072 de 2015). The employer pays it all.
 *
 * <p>The ARL can set a rate between the minimum and the maximum of the class; if yours differs from
 * the initial one, pass it with {@link Contributions.Builder#occupationalRiskRate(BigDecimal)}.
 */
public enum RiskClass {

  /** Minimal risk, such as office work: 0,522 %. */
  I("0.522"),

  /** Low risk: 1,044 %. */
  II("1.044"),

  /** Medium risk: 2,436 %. */
  III("2.436"),

  /** High risk: 4,350 %. */
  IV("4.350"),

  /** Maximum risk, such as work at heights or in mines: 6,960 %. */
  V("6.960");

  private final BigDecimal rate;

  RiskClass(String rate) {
    this.rate = new BigDecimal(rate);
  }

  /**
   * Returns the initial contribution rate of the class, as a percentage of the IBC.
   *
   * @return for example 0.522 for class I
   */
  public BigDecimal rate() {
    return rate;
  }

  /**
   * Returns the Spanish name of the class.
   *
   * @return for example "clase I"
   */
  public String label() {
    return "clase " + name();
  }
}
