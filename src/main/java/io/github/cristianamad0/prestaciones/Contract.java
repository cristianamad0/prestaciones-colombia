package io.github.cristianamad0.prestaciones;

import java.time.LocalDate;
import java.util.Objects;

/**
 * The kind of employment contract, which decides the dismissal compensation (art. 64 CST).
 *
 * <pre>{@code
 * Contract.indefinite();
 * Contract.fixedTerm(LocalDate.of(2026, 12, 31)); // agreed end of the current term
 * Contract.workOrLabor(40);                       // days the work was still expected to last
 * }</pre>
 */
public sealed interface Contract
    permits Contract.Indefinite, Contract.FixedTerm, Contract.WorkOrLabor {

  /**
   * An indefinite contract ("a término indefinido").
   *
   * @return the contract
   */
  static Contract indefinite() {
    return new Indefinite();
  }

  /**
   * A fixed-term contract ("a término fijo").
   *
   * @param agreedEnd last day of the current term, including any extension already running
   * @return the contract
   */
  static Contract fixedTerm(LocalDate agreedEnd) {
    return new FixedTerm(agreedEnd);
  }

  /**
   * A contract for a specific work or task ("por obra o labor determinada").
   *
   * @param remainingDays days the work was still expected to last when it ended, with 30-day months
   * @return the contract
   */
  static Contract workOrLabor(int remainingDays) {
    return new WorkOrLabor(remainingDays);
  }

  /** An indefinite contract ("a término indefinido"). */
  record Indefinite() implements Contract {}

  /**
   * A fixed-term contract ("a término fijo").
   *
   * @param agreedEnd last day of the current term
   */
  record FixedTerm(LocalDate agreedEnd) implements Contract {

    /**
     * Creates the contract.
     *
     * @param agreedEnd last day of the current term
     */
    public FixedTerm {
      Objects.requireNonNull(agreedEnd, "agreedEnd");
    }
  }

  /**
   * A contract for a specific work or task ("por obra o labor determinada").
   *
   * @param remainingDays days the work was still expected to last
   */
  record WorkOrLabor(int remainingDays) implements Contract {

    /**
     * Creates the contract.
     *
     * @param remainingDays days the work was still expected to last; not negative
     */
    public WorkOrLabor {
      Money.days(remainingDays, "remainingDays");
    }
  }
}
