/**
 * Colombian social benefits ("prestaciones sociales"), the final settlement of an employment
 * contract ("liquidación"), the monthly contributions to social security ("aportes") and the
 * income tax withheld from wages ("retención en la fuente").
 *
 * <ul>
 *   <li>{@link io.github.cristianamad0.prestaciones.Settlement}: the whole settlement of a contract,
 *       with periods, bases and formulas worked out.
 *   <li>{@link io.github.cristianamad0.prestaciones.SocialBenefits}: each formula on its own
 *       (cesantías, interest, prima, vacations).
 *   <li>{@link io.github.cristianamad0.prestaciones.DismissalCompensation}: compensation for
 *       dismissal without just cause (art. 64 CST).
 *   <li>{@link io.github.cristianamad0.prestaciones.Provisions}: what an employer sets aside each
 *       month.
 *   <li>{@link io.github.cristianamad0.prestaciones.Contributions}: the monthly social security and
 *       payroll contributions (health, pensions, solidarity fund, ARL, family compensation fund,
 *       ICBF, SENA), as they go into PILA.
 *   <li>{@link io.github.cristianamad0.prestaciones.Withholding}: the income tax withheld from a
 *       month's wages with procedure 1.
 *   <li>{@link io.github.cristianamad0.prestaciones.Days360}: days with 30-day months.
 *   <li>{@link io.github.cristianamad0.prestaciones.WageParameters}: minimum wage and transport
 *       allowance by year.
 * </ul>
 *
 * <p>This library computes amounts; it is not legal advice. Check special cases with a labor
 * professional.
 */
package io.github.cristianamad0.prestaciones;
