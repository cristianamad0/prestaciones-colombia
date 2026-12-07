package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class Days360Test {

  private static int days(String from, String to) {
    return Days360.between(LocalDate.parse(from), LocalDate.parse(to));
  }

  @Test
  void aWholeYearIs360Days() {
    assertEquals(360, days("2026-01-01", "2026-12-31"));
    assertEquals(360, days("2028-01-01", "2028-12-31"));
  }

  @Test
  void februaryCountsAsThirtyDays() {
    assertEquals(30, days("2026-02-01", "2026-02-28"));
    assertEquals(30, days("2028-02-01", "2028-02-29"));
    assertEquals(28, days("2028-02-01", "2028-02-28"));
    // Hired on the 15th: the 14 days before are not worked, out of 30.
    assertEquals(16, days("2026-02-15", "2026-02-28"));
    // Leaves on the 18th: 18/30 of the month (Función Pública, concepto 117631 de 2022).
    assertEquals(18, days("2026-02-01", "2026-02-18"));
  }

  @Test
  void dayThirtyOneDoesNotCount() {
    assertEquals(30, days("2026-03-01", "2026-03-31"));
    assertEquals(1, days("2026-03-30", "2026-03-31"));
    assertEquals(1, days("2026-03-31", "2026-03-31"));
    assertEquals(2, days("2026-01-31", "2026-02-01"));
  }

  @Test
  void countsAcrossYears() {
    assertEquals(1260, days("2023-03-01", "2026-08-30"));
    assertEquals(1260, days("2023-03-01", "2026-08-31"));
    assertEquals(583, days("2025-02-03", "2026-09-15"));
    assertEquals(1, days("2026-05-05", "2026-05-05"));
  }

  @Test
  void rejectsAnEndBeforeTheStart() {
    assertThrows(IllegalArgumentException.class, () -> days("2026-05-05", "2026-05-04"));
  }

  @Test
  void overlapCountsTheCommonDays() {
    LocalDate jan1 = LocalDate.parse("2026-01-01");
    LocalDate jun30 = LocalDate.parse("2026-06-30");
    assertEquals(10, Days360.overlap(jan1, jun30, LocalDate.parse("2026-06-21"), LocalDate.parse("2026-07-10")));
    assertEquals(0, Days360.overlap(jan1, jun30, LocalDate.parse("2026-07-01"), LocalDate.parse("2026-07-10")));
    assertEquals(180, Days360.overlap(jan1, jun30, LocalDate.parse("2025-01-01"), LocalDate.parse("2027-01-01")));
  }
}
