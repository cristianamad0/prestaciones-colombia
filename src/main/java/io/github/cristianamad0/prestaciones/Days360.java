package io.github.cristianamad0.prestaciones;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Counts days the way Colombian payroll does: every month has 30 days and the year has 360.
 *
 * <p>Both ends count. Day 31 does not exist (it counts as day 30), and the last day of February
 * counts as day 30, so a whole February is 30 days and someone who leaves on 18 February worked 18
 * days of it. The Departamento Administrativo de la Función Pública and payroll practice apply
 * this rule to salary and social benefits.
 *
 * <pre>{@code
 * Days360.between(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)); // 360
 * Days360.between(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));  // 30
 * Days360.between(LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 28)); // 16
 * Days360.between(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));  // 30
 * }</pre>
 */
public final class Days360 {

  private Days360() {}

  /**
   * Counts the days from one date to another, both included, with 30-day months.
   *
   * @param startInclusive the first day
   * @param endInclusive the last day; not before {@code startInclusive}
   * @return the number of days, at least 1
   * @throws IllegalArgumentException if {@code endInclusive} is before {@code startInclusive}
   */
  public static int between(LocalDate startInclusive, LocalDate endInclusive) {
    Objects.requireNonNull(startInclusive, "startInclusive");
    Objects.requireNonNull(endInclusive, "endInclusive");
    if (endInclusive.isBefore(startInclusive)) {
      throw new IllegalArgumentException(
          "The end " + endInclusive + " is before the start " + startInclusive);
    }
    return (endInclusive.getYear() - startInclusive.getYear()) * 360
        + (endInclusive.getMonthValue() - startInclusive.getMonthValue()) * 30
        + (dayOf(endInclusive) - dayOf(startInclusive))
        + 1;
  }

  /**
   * Counts the days two periods have in common, both ends included.
   *
   * @param start1 first day of the first period
   * @param end1 last day of the first period
   * @param start2 first day of the second period
   * @param end2 last day of the second period
   * @return the common days with 30-day months, or 0 if the periods do not meet
   */
  public static int overlap(LocalDate start1, LocalDate end1, LocalDate start2, LocalDate end2) {
    return intersection(start1, end1, start2, end2)
        .map(range -> between(range[0], range[1]))
        .orElse(0);
  }

  static Optional<LocalDate[]> intersection(
      LocalDate start1, LocalDate end1, LocalDate start2, LocalDate end2) {
    LocalDate start = start1.isAfter(start2) ? start1 : start2;
    LocalDate end = end1.isBefore(end2) ? end1 : end2;
    return end.isBefore(start) ? Optional.empty() : Optional.of(new LocalDate[] {start, end});
  }

  /** The day of the month on a 30-day calendar. */
  private static int dayOf(LocalDate date) {
    if (date.getDayOfMonth() == date.lengthOfMonth()) {
      return 30;
    }
    return Math.min(date.getDayOfMonth(), 30);
  }
}
