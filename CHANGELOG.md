# Changelog

## 0.2.0

- `Contributions`: aportes mensuales a seguridad social y parafiscales de un trabajador, como van en la PILA. Salud, pensión, Fondo de Solidaridad Pensional (subcuentas de solidaridad y subsistencia, de 1 % a 2 %), riesgos laborales por clase, caja de compensación, ICBF y SENA. Separa lo que paga el trabajador de lo que paga el empleador.
- Calcula el IBC con la regla del 40 % de los pagos no salariales (Ley 1393 de 2010), el mínimo de un salario mínimo proporcional a los días, el tope de 25 SMMLV y el 70 % del salario integral. La base de parafiscales no lleva la regla del 40 % ni el tope.
- Exoneración del art. 114-1 del Estatuto Tributario con `exemptEmployer()`, que solo se aplica a quienes ganan menos de 10 SMMLV. También cubre pensionados con `pensioner()`.
- Redondea como la PILA: el IBC al peso superior y cada aporte al múltiplo de 100 superior (Decreto 1990 de 2016). El redondeo queda a cargo del empleador.
- `RiskClass` (clases I a V con su tarifa inicial) y `Subsystem`.
- Rechaza periodos desde abril de 2027, cuando la Ley 2381 de 2024 cambia los aportes al Fondo de Solidaridad Pensional.

## 0.1.0

Primera versión.

- `Settlement`: liquidación completa del contrato con salario y auxilio pendientes, cesantías, intereses, prima, vacaciones e indemnización; descuenta licencias no remuneradas y explica cada fórmula.
- `SocialBenefits`: cada fórmula por separado.
- `DismissalCompensation`: art. 64 CST para contratos a término indefinido, fijo y por obra o labor, con la transición de la Ley 789 de 2002.
- `Provisions`: provisiones mensuales del empleador.
- `Days360`: días con meses de 30.
- `WageParameters`: salario mínimo y auxilio de transporte de 2018 a 2026.
