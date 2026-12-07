package io.github.cristianamad0.prestaciones;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Exact arithmetic on peso amounts, rounded once at the end to whole pesos. */
final class Money {

  private Money() {}

  /**
   * Divides exactly and rounds half up to whole pesos.
   *
   * @param numerator the exact numerator
   * @param denominator a positive divisor
   */
  static BigDecimal pesos(BigDecimal numerator, long denominator) {
    return numerator.divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP);
  }

  /** Checks that an amount is present, not negative and has at most two decimals. */
  static BigDecimal amount(BigDecimal value, String name) {
    Objects.requireNonNull(value, name);
    if (value.signum() < 0) {
      throw new IllegalArgumentException(name + " must not be negative: " + value);
    }
    if (value.stripTrailingZeros().scale() > 2) {
      throw new IllegalArgumentException(name + " can have at most two decimals: " + value);
    }
    return value;
  }

  /** Checks that a number of days is not negative. */
  static int days(int days, String name) {
    if (days < 0) {
      throw new IllegalArgumentException(name + " must not be negative: " + days);
    }
    return days;
  }

  /** Formats pesos the Colombian way, for notes: 1.750.905 or 1.750.905,50. */
  static String format(BigDecimal amount) {
    BigDecimal value = amount.stripTrailingZeros();
    if (value.scale() < 0) {
      value = value.setScale(0);
    }
    String plain = value.abs().toPlainString();
    int dot = plain.indexOf('.');
    String whole = dot < 0 ? plain : plain.substring(0, dot);
    String decimals = dot < 0 ? "" : "," + plain.substring(dot + 1);
    StringBuilder grouped = new StringBuilder();
    int first = whole.length() % 3 == 0 ? 3 : whole.length() % 3;
    grouped.append(whole, 0, first);
    for (int i = first; i < whole.length(); i += 3) {
      grouped.append('.').append(whole, i, i + 3);
    }
    return (amount.signum() < 0 ? "-" : "") + grouped + decimals;
  }
}
