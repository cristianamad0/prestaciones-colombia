# prestaciones-colombia

[![CI](https://github.com/cristianamad0/prestaciones-colombia/actions/workflows/ci.yml/badge.svg)](https://github.com/cristianamad0/prestaciones-colombia/actions/workflows/ci.yml) [![Maven Central](https://img.shields.io/maven-central/v/io.github.cristianamad0/prestaciones-colombia)](https://central.sonatype.com/artifact/io.github.cristianamad0/prestaciones-colombia) [![Javadoc](https://www.javadoc.io/badge/io.github.cristianamad0/prestaciones-colombia.svg)](https://www.javadoc.io/doc/io.github.cristianamad0/prestaciones-colombia) [![OpenSSF Best Practices](https://www.bestpractices.dev/projects/18207/badge)](https://www.bestpractices.dev/projects/18207)

**Prestaciones sociales**, **liquidación del contrato de trabajo**, **aportes a seguridad social** y **retención en la fuente por salarios** en Colombia para Java 17+, **sin dependencias**: cesantías, intereses sobre cesantías, prima de servicios, vacaciones, indemnización por despido sin justa causa (art. 64 CST), provisiones mensuales, aportes de la PILA (salud, pensión, Fondo de Solidaridad, ARL, caja, ICBF y SENA) y retención con el procedimiento 1.

- Cuenta los días como la nómina colombiana: meses de 30 días y años de 360, con febrero completo de 30.
- Trae el salario mínimo y el auxilio de transporte de 2018 a 2026, y decide solo si el auxilio entra en la base.
- Descuenta licencias no remuneradas y suspensiones de cada periodo.
- Calcula con aritmética exacta y redondea al peso una sola vez, al final de cada concepto.
- Cada línea de la liquidación dice cómo se calculó (`2.000.000 × 255 / 360`), para revisarla o mostrarla.
- Los aportes separan lo que paga el trabajador de lo que paga el empleador y redondean como la PILA.
- La retención depura la base paso a paso, con cada tope en UVT, y cita la norma de cada regla.

## Instalación

```xml
<dependency>
  <groupId>io.github.cristianamad0</groupId>
  <artifactId>prestaciones-colombia</artifactId>
  <version>0.3.0</version>
</dependency>
```

Gradle: `implementation("io.github.cristianamad0:prestaciones-colombia:0.3.0")`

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

## Aportes a seguridad social y parafiscales

Lo que se paga cada mes en la PILA por un trabajador, separado entre trabajador y empleador. Con salario mínimo de 2026, en una empresa exonerada por el art. 114-1 del Estatuto Tributario:

```java
Contributions aportes = Contributions.builder(new BigDecimal("1750905"), YearMonth.of(2026, 9))
    .exemptEmployer()
    .calculate();

aportes.worker();   // 140072: se descuenta del pago
aportes.employer(); // 289528
aportes.total();    // 429600: lo que va en la PILA
System.out.print(aportes);
```

```
Aportes de 2026-09 (30 días)
IBC salud, pensión y ARL: 1.750.905
Base de parafiscales: 1.750.905
                                  Trabajador    Empleador        Total
Salud                                 70.036           64       70.100   1.750.905 × 4 %; el empleador no paga su 8,5 % (art. 114-1 ET)
Pensión                               70.036      210.164      280.200   1.750.905 × 16 % (12 % empleador, 4 % trabajador)
Riesgos laborales (ARL)                    0        9.200        9.200   1.750.905 × 0,522 % (clase I)
Caja de compensación familiar              0       70.100       70.100   1.750.905 × 4 %
Total                                140.072      289.528      429.600
```

Cada línea también está en `aportes.items()` con su base, tarifas, valores y detalle.

### Opciones del builder

| Método | Para qué |
|---|---|
| `days(días)` | Días pagados en el mes, de 1 a 30, si el trabajador entró o salió ese mes. Febrero también cuenta 30. |
| `variablePay(monto)` | Horas extra, recargos y comisiones pagados en el mes. Entran completos en las dos bases. |
| `nonSalaryPayments(monto)` | Pagos pactados como no salariales que remuneran el trabajo. Lo que pase del 40 % de la remuneración total entra en el IBC de salud, pensión y ARL. |
| `integralSalary()` | Salario integral: las dos bases son el 70 %. Exige al menos 13 SMMLV. |
| `riskClass(clase)` / `occupationalRiskRate(%)` | Clase de riesgo de la ARL (I por defecto), o la tarifa exacta si la ARL te cobra otra dentro del rango de la clase. |
| `exemptEmployer()` | Exoneración del art. 114-1 ET: sin el 8,5 % de salud del empleador, ICBF ni SENA para quien gana menos de 10 SMMLV. Aplica a sociedades y personas jurídicas declarantes de renta, y a personas naturales con dos o más trabajadores. |
| `pensioner()` | Trabajador ya pensionado: sin pensión ni Fondo de Solidaridad. |
| `wageParameters(...)` | Salario mínimo de un año que esta versión todavía no trae. |

### Reglas de los aportes

| Concepto | Tarifa | Quién paga | Base |
|---|---|---|---|
| Salud (Ley 100, art. 204) | 12,5 % | 8,5 % empleador, 4 % trabajador | IBC |
| Pensión (Ley 100, art. 20) | 16 % | 12 % empleador, 4 % trabajador | IBC |
| Fondo de Solidaridad Pensional (Ley 100, art. 27) | 1 % desde 4 SMMLV; 1,2 % desde 16; 1,4 % desde 17; 1,6 % desde 18; 1,8 % de 19 a 20; 2 % por encima de 20 | Trabajador | IBC |
| Riesgos laborales (Decreto 1772 de 1994) | 0,522 % a 6,96 % según la clase | Empleador | IBC |
| Caja de compensación familiar | 4 % | Empleador | Base de parafiscales |
| ICBF | 3 % | Empleador | Base de parafiscales |
| SENA | 2 % | Empleador | Base de parafiscales |

- **IBC de salud, pensión y ARL**: el salario de los días pagados más lo variable del mes, más lo que los pagos no salariales superen del 40 % de la remuneración total (Ley 1393 de 2010, art. 30). No puede ser menor que un salario mínimo proporcional a los días ni mayor que 25 SMMLV.
- **Base de parafiscales**: el salario pagado en el mes, sin la regla del 40 % y sin tope.
- **Fondo de Solidaridad**: la mitad del 1 % va a la subcuenta de solidaridad y el resto, con el adicional desde 16 SMMLV, a la de subsistencia. En un mes incompleto se mira el ingreso mensual: el IBC llevado a 30 días.
- **Auxilio de transporte**: no entra en ninguna base.
- **Redondeo**: el IBC sube al peso siguiente y cada aporte al múltiplo de 100 siguiente, como exige la PILA (Decreto 780 de 2016, art. 3.2.1.5). Al trabajador se le descuenta su porcentaje exacto, redondeado al peso; la diferencia la paga el empleador.

La reforma pensional (Ley 2381 de 2024) empieza el 1 de abril de 2027 y cambia los aportes al Fondo de Solidaridad. Esta versión rechaza los periodos desde esa fecha hasta que la librería se actualice.

## Retención en la fuente por salarios

La retención mensual de un trabajador con el procedimiento 1 (art. 385 del Estatuto Tributario). Con un salario de 7.350.000 en 2026 y sus aportes obligatorios:

```java
Contributions aportes = Contributions.builder(new BigDecimal("7350000"), YearMonth.of(2026, 3))
    .calculate();

Withholding retencion = Withholding.builder(new BigDecimal("7350000"), YearMonth.of(2026, 3))
    .contributions(aportes) // 661.500: salud, pensión y Fondo de Solidaridad del trabajador
    .calculate();

retencion.taxableBase(); // 5016375
retencion.amount();      // 7761
System.out.print(retencion);
```

```
Retención en la fuente de 2026-03 (procedimiento 1, UVT 52.374)
Pagos laborales                         7.350.000
(-) Ingresos no constitutivos             661.500
(=) Ingreso neto                        6.688.500
(-) Deducciones art. 387                        0
(-) Pensiones voluntarias y AFC                 0
(-) Renta exenta del 25 %               1.672.125
(=) Base gravable                       5.016.375
Base en UVT                                 95,78
Retención                                   7.761
```

### Opciones del builder

| Método | Para qué |
|---|---|
| `mandatoryContributions(monto)` / `contributions(aportes)` | Aportes obligatorios del trabajador a salud, pensión y Fondo de Solidaridad. |
| `voluntaryPensionContributions(monto)` | Aportes voluntarios al fondo obligatorio (RAIS). |
| `housingInterest(monto)` | Intereses del crédito o leasing de vivienda pagados en el mes. |
| `dependent()` | El trabajador certificó al menos un dependiente. |
| `prepaidHealth(monto)` | Medicina prepagada o seguro de salud pagado en el mes. |
| `voluntarySavings(monto)` | Fondos de pensiones voluntarias, cuentas AFC y AVC. |
| `yearToDate(usado)` | Usa los topes anuales como cupo del año, descontando lo que usaron los meses anteriores. |
| `fortyPercentLimitOnly()` | Aplica solo el límite del 40 %, sin las 1.340 UVT, como lo lee la DIAN. |

### Reglas de la retención

| Paso | Regla | Norma |
|---|---|---|
| Ingresos no constitutivos | Aportes obligatorios del trabajador a salud, pensión y Fondo de Solidaridad. Aportes voluntarios al RAIS hasta el 25 % del ingreso laboral y 2.500 UVT al año. | Arts. 55 y 56 ET |
| Dependientes | 10 % de los pagos laborales brutos, hasta 32 UVT al mes. Es una sola deducción, sin importar cuántos dependientes haya. | Art. 387 ET |
| Medicina prepagada | Hasta 16 UVT al mes. | Art. 387 ET |
| Intereses de vivienda | Hasta 100 UVT al mes. | Art. 387 ET; tope mensual del Decreto 359 de 2020 |
| Pensiones voluntarias, AFC y AVC | Juntas, hasta el 30 % del ingreso laboral y 3.800 UVT al año. | Arts. 126-1 y 126-4 ET |
| Renta exenta del 25 % | Sobre lo que queda después de los pasos anteriores, hasta 790 UVT al año. | Art. 206 num. 10 ET (Ley 2277 de 2022) |
| Límite general | Deducciones y rentas exentas juntas: hasta el 40 % del ingreso neto y 1.340 UVT al año. Si se pasan, el recorte sale primero del 25 %, luego de las pensiones voluntarias y AFC y por último de las deducciones. | Art. 388 ET; art. 1.2.4.1.6 par. 3 DUR (Decreto 2231 de 2023) |
| Tabla | 0 % hasta 95 UVT; 19 % hasta 150; 28 % + 10 UVT hasta 360; 33 % + 69 UVT hasta 640; 35 % + 162 UVT hasta 945; 37 % + 268 UVT hasta 2.300; 39 % + 770 UVT en adelante. | Art. 383 ET (Ley 2010 de 2019) y art. 1.2.4.1.17 DUR |
| Redondeo | La retención se aproxima al peso más cercano. Antes de eso no se redondea nada. | Decreto 2026 de 1983, art. 19 |

**UVT por año**: 2023, 42.412 (Resolución 001264 de 2022); 2024, 47.065 (Resolución 000187 de 2023); 2025, 49.799 (Resolución 000193 de 2024); 2026, 52.374 (Resolución 000238 de 2025). La UVT de 2027 todavía es un proyecto de la DIAN, así que esta versión rechaza 2027 hasta que salga la resolución definitiva.

**Topes anuales**. La ley fija en el año el tope del 25 % (790 UVT), el límite general (1.340 UVT), los aportes voluntarios al RAIS (2.500 UVT) y las pensiones voluntarias y AFC (3.800 UVT). Por defecto cada mes recibe la doceava parte, que no necesita historial y nunca se pasa del año. Si prefieres usarlos como cupo anual, pasa lo que ya se usó con `yearToDate(...)`, empezando en enero con `Withholding.YearToDate.NONE`. Cada resultado trae en `yearToDate()` los totales actualizados para el mes siguiente:

```java
Withholding.YearToDate usado = Withholding.YearToDate.NONE;
for (int mes = 1; mes <= 12; mes++) {
  Withholding r = Withholding.builder(salario, YearMonth.of(2026, mes))
      .contributions(aportesDelMes)
      .yearToDate(usado)
      .calculate();
  usado = r.yearToDate();
}
```

**El límite de 1.340 UVT**. El Decreto 2231 de 2023 lo incluyó en la depuración de la retención (art. 1.2.4.1.6 par. 3 del DUR), y la librería lo aplica por defecto. La DIAN, en cambio, dice que ese límite solo es de la declaración de renta. Así lo dice su compilación de doctrina sobre la Ley 2277 de 2022 (Concepto 011383 del 11 de junio de 2024). Si sigues esa lectura, usa `fortyPercentLimitOnly()`. Con los topes por doceavas, solo puede haber diferencia cuando el ingreso neto pasa de unas 279 UVT al mes, porque por debajo de eso el 40 % es el límite más bajo.

**La tabla tiene saltos**. Una base de exactamente 150 UVT queda en la fila del 19 % (10,45 UVT), y un peso más pasa a la del 28 %, que empieza en 10 UVT. La librería aplica la tabla tal como está escrita.

**Qué no cubre**: el procedimiento 2, las cesantías y sus intereses, las pensiones, la indemnización por despido, los trabajadores sin contrato laboral, la prima de servicios depurada por separado y la deducción de 72 UVT por dependiente del art. 336 ET, que solo aplica en la declaración de renta.

**Reforma en trámite**. El proyecto de Ley de Rescate Económico (PL 477 de 2026 Cámara, 328 de 2026 Senado) cambiaría la tabla, el tope del 25 % y la deducción por dependientes. Esta versión aplica las normas vigentes al 8 de diciembre de 2026. Si la reforma se aprueba, una versión nueva aplicará las reglas nuevas desde su vigencia.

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
- No calcula la sanción moratoria del art. 65. La retención cubre solo el procedimiento 1 sobre pagos laborales del mes.
- Los aportes son los de un mes normal de un trabajador dependiente. No cubren cotización por semanas o días de tiempo parcial, aprendices, independientes ni novedades del mes (incapacidades, licencias, vacaciones), que cambian la base de algunos subsistemas.

## Proyectos relacionados

- [recargos-colombia](https://github.com/cristianamad0/recargos-colombia): recargos nocturnos, dominicales y horas extra, para sacar el promedio variable.
- [festivos-colombia](https://github.com/cristianamad0/festivos-colombia): festivos y días hábiles.
- [colombia-mcp](https://github.com/cristianamad0/colombia-mcp): estas mismas herramientas para asistentes de IA.

## Promesas y cómo se comprueban

Solo aparece aquí lo que una prueba o el build revisa. Las pruebas de propiedades generan miles de casos al azar con una semilla fija, así que si una falla, el mensaje trae el caso y se repite igual.

| Promesa | Cómo se comprueba |
| --- | --- |
| Cada mes completo vale 30 días (febrero también) y cada año 360 | `PropiedadesTest`, en meses y años al azar entre 2000 y 2039. |
| Los días se suman al partir un periodo a fin de mes, y el cruce de dos periodos es simétrico y no supera a ninguno | `PropiedadesTest`, con periodos al azar. |
| Un año da un salario de cesantías y el 12 % de intereses; 180 días, medio salario de prima; 720 días, un salario de vacaciones | `PropiedadesTest`, con 5.000 salarios al azar. |
| Las cesantías por tramos suman lo mismo que juntas, y crecen con los días | `PropiedadesTest` (diferencia máxima de un peso por redondeo). |
| El total de la liquidación es la suma de sus conceptos, y los aportes del trabajador y del empleador suman el total | `PropiedadesTest`, con fechas, salarios y despidos al azar en los años con salario mínimo conocido. |
| Funciona en Java 17 y 21 | CI compila y corre todas las pruebas en ambas versiones en cada cambio. |
| La cobertura no baja | JaCoCo mide líneas y ramas cubiertas; el build falla si quedan por debajo del piso fijado en `pom.xml`. La cifra de cada ejecución aparece en el resumen del job de CI. |
| Los casos conocidos dan el resultado esperado | 62 pruebas de ejemplo con valores escritos a mano. |

No cubren: las pruebas no reemplazan la revisión de un contador o abogado; ver Antes de usarlo en producción.

## Seguridad

[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/cristianamad0/prestaciones-colombia/badge)](https://scorecard.dev/viewer/?uri=github.com/cristianamad0/prestaciones-colombia)

Cada semana y en cada cambio a `main`, [OpenSSF Scorecard](https://scorecard.dev) revisa las prácticas de seguridad del repositorio: permisos de los workflows, acciones fijadas, dependencias al día y política de seguridad, entre otras. El detalle queda en la pestaña *Security* de GitHub.

Además, [CodeQL](https://codeql.github.com) revisa el código y los workflows en cada pull request, las acciones están fijadas por SHA y [SECURITY.md](SECURITY.md) explica cómo reportar una vulnerabilidad.

## Contribuir

Mira [CONTRIBUTING.md](CONTRIBUTING.md). Ideas: novedades de la PILA (incapacidades, licencias, vacaciones), retención en la fuente sobre la indemnización y por el procedimiento 2, cesantías del régimen retroactivo.

## Licencia

[MIT](LICENSE)

---

## English

Colombian social benefits, final settlement and monthly social security contributions for Java 17+, with no dependencies: cesantías (severance pay), their 12 % interest, prima de servicios (service bonus), vacation pay, compensation for dismissal without just cause (art. 64 of the Labor Code), monthly provisions, and the PILA contributions (health, pensions, solidarity fund, occupational risk, family compensation fund, ICBF, SENA) split between worker and employer. For contributions, start with `Contributions.builder(monthlySalary, YearMonth)`. For the income tax withheld from wages (procedure 1, art. 383 ET table, UVT of 2023 to 2026), use `Withholding.builder(laborPayments, YearMonth)`. Days are counted with 30-day months; the minimum wage and transport allowance of 2018 to 2026 are included. Start with `Settlement.builder(hireDate, endDate, monthlySalary)`; each item explains its formula.

What is tested: property-based tests over thousands of random inputs (fixed seed, so any failure can be replayed), plus example tests; CI on Java 17 and 21; a JaCoCo line and branch coverage floor that fails the build if coverage drops. Details in the Spanish table above.
