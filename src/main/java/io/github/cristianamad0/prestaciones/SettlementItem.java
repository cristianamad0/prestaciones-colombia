package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One line of a settlement.
 *
 * @param concept what is paid
 * @param from first day of the period this item covers
 * @param to last day of the period
 * @param days days counted, with 30-day months and without unpaid leave
 * @param base the monthly amount the formula uses
 * @param amount what is owed, in whole pesos
 * @param detail how it was calculated, in Spanish, for example "2.000.000 × 180 / 360"
 */
public record SettlementItem(
    Concept concept,
    LocalDate from,
    LocalDate to,
    int days,
    BigDecimal base,
    BigDecimal amount,
    String detail) {

  /**
   * Creates an item.
   *
   * @param concept what is paid
   * @param from first day of the period
   * @param to last day of the period
   * @param days days counted
   * @param base the monthly amount the formula uses
   * @param amount what is owed
   * @param detail how it was calculated
   */
  public SettlementItem {
    Objects.requireNonNull(concept, "concept");
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    Objects.requireNonNull(base, "base");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(detail, "detail");
  }
}
