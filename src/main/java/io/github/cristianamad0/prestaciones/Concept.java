package io.github.cristianamad0.prestaciones;

/** The items of a final settlement ("liquidación del contrato de trabajo"). */
public enum Concept {

  /** Salary of the last days not yet paid ("salario pendiente"). */
  UNPAID_SALARY("Salario pendiente"),

  /** Transport allowance of the last days not yet paid. */
  UNPAID_TRANSPORT_ALLOWANCE("Auxilio de transporte pendiente"),

  /** Cesantías ("auxilio de cesantía"). */
  SEVERANCE("Cesantías"),

  /** Interest on cesantías. */
  SEVERANCE_INTEREST("Intereses sobre cesantías"),

  /** Prima de servicios. */
  SERVICE_BONUS("Prima de servicios"),

  /** Vacations not taken, paid in money ("vacaciones compensadas"). */
  VACATION("Vacaciones"),

  /** Compensation for dismissal without just cause (art. 64 CST). */
  DISMISSAL_COMPENSATION("Indemnización por despido sin justa causa");

  private final String label;

  Concept(String label) {
    this.label = label;
  }

  /**
   * Returns the Spanish name used on Colombian settlement documents.
   *
   * @return for example "Prima de servicios"
   */
  public String label() {
    return label;
  }
}
