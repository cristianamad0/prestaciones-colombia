# prestaciones-colombia

[![CI](https://github.com/cristianamad0/prestaciones-colombia/actions/workflows/ci.yml/badge.svg)](https://github.com/cristianamad0/prestaciones-colombia/actions/workflows/ci.yml) [![Maven Central](https://img.shields.io/maven-central/v/io.github.cristianamad0/prestaciones-colombia)](https://central.sonatype.com/artifact/io.github.cristianamad0/prestaciones-colombia)

**Prestaciones sociales** y **liquidación del contrato de trabajo** en Colombia para Java 17+, **sin dependencias**: cesantías, intereses sobre cesantías, prima de servicios, vacaciones, indemnización por despido sin justa causa (art. 64 CST) y provisiones mensuales.

- Cuenta los días como la nómina colombiana: meses de 30 días y años de 360, con febrero completo de 30.
- Trae el salario mínimo y el auxilio de transporte de 2018 a 2026, y decide solo si el auxilio entra en la base.
- Descuenta licencias no remuneradas y suspensiones de cada periodo.
- Calcula con aritmética exacta y redondea al peso una sola vez, al final de cada concepto.
- Cada línea de la liquidación dice cómo se calculó (`2.000.000 × 255 / 360`), para revisarla o mostrarla.

## Instalación

```xml
<dependency>
  <groupId>io.github.cristianamad0</groupId>
  <artifactId>prestaciones-colombia</artifactId>
  <version>0.1.0</version>
</dependency>
```

Gradle: `implementation("io.github.cristianamad0:prestaciones-colombia:0.1.0")`

## Liquidación completa

Un trabajador con salario mínimo de 2026, contratado el 3 de febrero de 2025 y despedido sin justa causa el 15 de septiembre de 2026, que ya disfrutó 15 días de vacaciones y no ha recibido el salario de septiembre:

```java
Settlement liquidacion = Settlement.builder(
        LocalDate.of(2025, 2, 3), LocalDate.of(2026, 9, 15), new BigDecimal("1750905"))
    .vacationDaysTaken(new BigDecimal("15"))
    .unpaidSalarySince(LocalDate.of(2026, 9, 1))
    .dismissedWithoutJustCause(Contract.indefinite())
    .calculate();

liquidacion.amount(Concept.SEVERANCE); // 1416667
liquidacion.total();                   // 5970010
System.out.print(liquidacion);
```

```
Liquidación 2025-02-03 a 2026-09-15
Salario pendiente                                 875.453   1.750.905 / 30 × 15 días
Auxilio de transporte pendiente                   124.548   249.095 / 30 × 15 días
Cesantías                                       1.416.667   2.000.000 × 255 / 360
Intereses sobre cesantías                         120.417   1.416.667 × 255 × 12 % / 360
Prima de servicios                                416.667   2.000.000 × 75 / 360
Vacaciones                                        542.294   1.750.905 × (583 / 24 − 15) / 30; causados 24,29 días hábiles
Indemnización por despido sin justa causa       2.473.964   1.750.905 / 30 × 42,39 días (art. 64 CST, menos de 10 SMMLV)
Total                                           5.970.010
```

Cada concepto también está en `liquidacion.items()` con su periodo, días, base, valor y detalle.

### Opciones del builder

| Método | Para qué |
|---|---|
| `averageVariablePay(monto)` | Promedio mensual de horas extra, recargos y comisiones. Entra en cesantías, intereses, prima e indemnización. |
| `averageVariablePayForVacation(monto)` | Lo variable que sí cuenta para vacaciones (por ejemplo comisiones). El art. 192 CST deja por fuera las horas extra y el trabajo en días de descanso. |
| `integralSalary()` | Salario integral: sin cesantías, intereses, prima ni auxilio de transporte. Exige al menos 13 SMMLV. |
| `transportAllowance(monto)` | Fija el auxilio de transporte en vez de decidirlo por el salario: `0` si la empresa da el transporte, o el auxilio de conectividad del trabajo en casa. |
| `unpaidLeave(desde, hasta)` | Licencia no remunerada o suspensión. Se descuenta de cada periodo donde caiga, una sola vez aunque se crucen. |
| `vacationDaysTaken(días)` / `pendingVacationDays(días)` | Vacaciones disfrutadas en todo el contrato, o directamente los días hábiles pendientes. |
| `unpaidSalarySince(fecha)` | Salario y auxilio pendientes desde esa fecha hasta el último día. |
| `severanceFrom(fecha)` / `serviceBonusFrom(fecha)` | Desde cuándo están pendientes las cesantías o la prima, si no es el 1 de enero o el inicio del semestre. |
| `dismissedWithoutJustCause(contrato)` | Agrega la indemnización: `Contract.indefinite()`, `Contract.fixedTerm(finPactado)` o `Contract.workOrLabor(díasQueFaltaban)`. |
| `wageParameters(...)` | Salario mínimo y auxilio de un año que esta versión todavía no trae. |

## Cada fórmula por separado

```java
BigDecimal base = new BigDecimal("2000000"); // 1.750.905 + 249.095 de auxilio
BigDecimal cesantias = SocialBenefits.severance(base, 360);       // 2000000
SocialBenefits.severanceInterest(cesantias, 360);                 // 240000
SocialBenefits.serviceBonus(base, 180);                           // 1000000
SocialBenefits.vacationPay(new BigDecimal("1750905"), 360);       // 875453

Days360.between(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)); // 30

DismissalCompensation.calculate(Contract.indefinite(),
    LocalDate.of(2023, 3, 1), LocalDate.of(2026, 8, 30), new BigDecimal("3000000"));
// 80 días de salario: 8000000

Provisions.monthly(new BigDecimal("1750905"), 2026).total(); // 426288 al mes
```

## Reglas que aplica

| Concepto | Fórmula | Base |
|---|---|---|
| Cesantías (art. 249 CST) | base × días / 360 | salario + promedio variable + auxilio de transporte |
| Intereses (Ley 52 de 1975) | cesantías × días × 12 % / 360 | las cesantías del mismo periodo |
| Prima de servicios (art. 306 CST) | base × días del semestre / 360 | igual que cesantías |
| Vacaciones (arts. 186, 189 y 192 CST) | salario × días / 720, menos lo disfrutado | salario sin auxilio de transporte |
| Indemnización (art. 64 CST) | salario / 30 × días de indemnización | salario + promedio variable, sin auxilio |

**Indemnización por despido sin justa causa** (art. 64 CST, modificado por la Ley 789 de 2002; la Ley 2466 de 2025 no cambió la tabla):

- Término indefinido, menos de 10 SMMLV: 30 días por el primer año o fracción y 20 días por cada año siguiente, proporcional por fracción.
- Término indefinido, 10 SMMLV o más: 20 días por el primer año y 15 por cada año siguiente.
- Quienes tenían 10 años o más de servicio cuando entró en vigencia la Ley 789 (27 de diciembre de 2002), es decir contratados hasta el 27 de diciembre de 1992, conservan la tabla de la Ley 50 de 1990: 45 días por el primer año y 40 por cada año siguiente.
- Término fijo: los salarios del tiempo que faltaba para terminar el plazo pactado.
- Obra o labor: el tiempo que faltaba de la obra, mínimo 15 días.

**Auxilio de transporte**: entra en la base de cesantías y prima cuando el salario fijo es de hasta 2 SMMLV del año en que termina el contrato (con el límite incluido). Nunca entra en vacaciones ni en la indemnización.

**Días**: todos los meses tienen 30 días y ambos extremos cuentan. Si alguien se retira el 18 de febrero se le cuentan 18 días de febrero, y un febrero completo vale 30 días.

## Salario mínimo y auxilio de transporte

| Año | SMMLV | Auxilio de transporte |
|---|---|---|
| 2026 | 1.750.905 | 249.095 |
| 2025 | 1.423.500 | 200.000 |
| 2024 | 1.300.000 | 162.000 |
| 2023 | 1.160.000 | 140.606 |
| 2018 a 2022 | incluidos | incluidos |

Cada diciembre sale el decreto del año siguiente y una versión nueva de la librería lo agrega. Mientras tanto, pasa los valores con `new WageParameters(año, salarioMínimo, auxilio)`; para un año desconocido la librería no adivina, falla con un mensaje claro.

## Antes de usarlo en producción

- Esto calcula valores; no es asesoría legal. Casos especiales (tiempo parcial, servicio doméstico por días, convenciones o pactos por encima de la ley, cesantías de años anteriores sin consignar) necesitan revisión de un profesional laboral.
- Si el salario cambió en los últimos tres meses, el art. 253 CST pide el promedio del periodo: pásalo como salario.
- No calcula aportes a seguridad social, retención en la fuente ni la sanción moratoria del art. 65.

## Proyectos relacionados

- [recargos-colombia](https://github.com/cristianamad0/recargos-colombia): recargos nocturnos, dominicales y horas extra, para sacar el promedio variable.
- [festivos-colombia](https://github.com/cristianamad0/festivos-colombia): festivos y días hábiles.
- [colombia-mcp](https://github.com/cristianamad0/colombia-mcp): estas mismas herramientas para asistentes de IA.

## Contribuir

Mira [CONTRIBUTING.md](CONTRIBUTING.md). Ideas: aportes a seguridad social y parafiscales, retención en la fuente sobre la indemnización, cesantías del régimen retroactivo.

## Licencia

[MIT](LICENSE)

---

## English

Colombian social benefits and final settlement for Java 17+, with no dependencies: cesantías (severance pay), their 12 % interest, prima de servicios (service bonus), vacation pay, compensation for dismissal without just cause (art. 64 of the Labor Code) and monthly provisions. Days are counted with 30-day months; the minimum wage and transport allowance of 2018 to 2026 are included. Start with `Settlement.builder(hireDate, endDate, monthlySalary)`; each item explains its formula.
