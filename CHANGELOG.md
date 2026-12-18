# Changelog

## Sin publicar

- Pruebas de propiedades con miles de casos al azar y semilla fija, piso de cobertura que hace fallar el build si baja, y una tabla de promesas y cómo se comprueban en el README. No cambia el código publicado.

## 0.3.0

- `Withholding`: retención en la fuente por salarios con el procedimiento 1. Depura la base en el orden del art. 388 del Estatuto Tributario: ingresos no constitutivos (aportes obligatorios y voluntarios al RAIS), deducciones del art. 387 (dependientes, medicina prepagada, intereses de vivienda), pensiones voluntarias y AFC, renta exenta del 25 % y límite general. Luego aplica la tabla del art. 383.
- Cada tope en UVT con su norma, y la UVT de 2023 a 2026 con su resolución de la DIAN (`Withholding.uvt(año)`).
- Los topes anuales (790, 1.340, 2.500 y 3.800 UVT) van por doceavas partes por defecto, o como cupo anual con `yearToDate(...)`.
- Aplica el límite de 1.340 UVT del Decreto 2231 de 2023. Con `fortyPercentLimitOnly()` aplica solo el 40 %, como lee la DIAN el art. 388.
- `contributions(aportes)` toma los aportes del trabajador de un resultado de `Contributions`.
- Redondea la retención al peso más cercano (Decreto 2026 de 1983) sin redondeos intermedios.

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
