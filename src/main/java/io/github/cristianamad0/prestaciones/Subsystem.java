package io.github.cristianamad0.prestaciones;

/**
 * The lines of a monthly contributions return: social security and payroll contributions
 * ("aportes a seguridad social y parafiscales"), in the order PILA lists them.
 */
public enum Subsystem {

  /** Health ("salud"), 12,5 % of the IBC: 8,5 % employer and 4 % worker. */
  HEALTH("Salud"),

  /** Pensions ("pensión"), 16 % of the IBC: 12 % employer and 4 % worker. */
  PENSION("Pensión"),

  /**
   * Solidarity subaccount of the Fondo de Solidaridad Pensional: 0,5 % of the IBC, paid by
   * workers whose income is at least 4 minimum wages.
   */
  SOLIDARITY_FUND("FSP, subcuenta de solidaridad"),

  /**
   * Subsistence subaccount of the Fondo de Solidaridad Pensional: 0,5 % of the IBC from 4 minimum
   * wages, plus 0,2 % to 1 % more from 16 minimum wages.
   */
  SUBSISTENCE_FUND("FSP, subcuenta de subsistencia"),

  /** Occupational risk ("riesgos laborales", ARL), paid by the employer by risk class. */
  OCCUPATIONAL_RISK("Riesgos laborales (ARL)"),

  /** Family compensation fund ("caja de compensación familiar"), 4 % of the payroll base. */
  FAMILY_COMPENSATION("Caja de compensación familiar"),

  /** Instituto Colombiano de Bienestar Familiar, 3 % of the payroll base. */
  ICBF("ICBF"),

  /** Servicio Nacional de Aprendizaje, 2 % of the payroll base. */
  SENA("SENA");

  private final String label;

  Subsystem(String label) {
    this.label = label;
  }

  /**
   * Returns the Spanish name used on Colombian payroll documents.
   *
   * @return for example "Caja de compensación familiar"
   */
  public String label() {
    return label;
  }
}
