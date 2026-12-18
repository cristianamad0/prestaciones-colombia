package io.github.cristianamad0.prestaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de propiedades: fechas, salarios y días generados al azar, con una semilla fija para que
 * cualquier falla se pueda repetir.
 */
class PropiedadesTest {

  private static final long SEMILLA = 20261218L;
  private static final int CASOS = 5_000;

  private static LocalDate fecha(SplittableRandom azar) {
    return LocalDate.of(2000, 1, 1).plusDays(azar.nextInt(40 * 365));
  }

  private static BigDecimal salario(SplittableRandom azar) {
    return BigDecimal.valueOf(azar.nextLong(500_000, 50_000_000));
  }

  @Test
  void cadaMesCompletoValeTreintaDiasYCadaAnio360() {
    SplittableRandom azar = new SplittableRandom(SEMILLA);
    for (int i = 0; i < CASOS; i++) {
      YearMonth mes = YearMonth.from(fecha(azar));
      assertEquals(30, Days360.between(mes.atDay(1), mes.atEndOfMonth()), mes::toString);
      int anio = mes.getYear();
      assertEquals(360, Days360.between(LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31)), () -> "año " + anio);
    }
  }

  @Test
  void losDiasSeSumanAlPartirAFinDeMes() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 1);
    for (int i = 0; i < CASOS; i++) {
      LocalDate desde = fecha(azar);
      LocalDate corte = YearMonth.from(desde).plusMonths(azar.nextInt(0, 36)).atEndOfMonth();
      LocalDate hasta = corte.plusDays(azar.nextInt(1, 1000));
      String caso = desde + " / " + corte + " / " + hasta;
      assertEquals(
          Days360.between(desde, hasta),
          Days360.between(desde, corte) + Days360.between(corte.plusDays(1), hasta),
          caso);
      assertTrue(Days360.between(desde, hasta) >= Days360.between(desde, corte), caso);
    }
  }

  @Test
  void elCruceDePeriodosEsSimetricoYNoSuperaNingunoDeLosDos() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 2);
    for (int i = 0; i < CASOS; i++) {
      LocalDate a1 = fecha(azar);
      LocalDate a2 = a1.plusDays(azar.nextInt(0, 800));
      LocalDate b1 = fecha(azar);
      LocalDate b2 = b1.plusDays(azar.nextInt(0, 800));
      int cruce = Days360.overlap(a1, a2, b1, b2);
      String caso = a1 + ".." + a2 + " y " + b1 + ".." + b2;
      assertEquals(cruce, Days360.overlap(b1, b2, a1, a2), caso);
      assertTrue(cruce >= 0, caso);
      assertTrue(cruce <= Days360.between(a1, a2) && cruce <= Days360.between(b1, b2), caso);
      assertEquals(Days360.between(a1, a2), Days360.overlap(a1, a2, a1, a2), caso);
    }
  }

  @Test
  void unAnioCompletoDaUnSalarioDeCesantiasYDocePorCientoDeIntereses() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 3);
    for (int i = 0; i < CASOS; i++) {
      BigDecimal base = salario(azar);
      BigDecimal cesantias = SocialBenefits.severance(base, 360);
      assertEquals(base, cesantias, base::toString);
      assertEquals(
          cesantias.multiply(new BigDecimal("0.12")).setScale(0, RoundingMode.HALF_UP),
          SocialBenefits.severanceInterest(cesantias, 360),
          base::toString);
      assertEquals(base.divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP), SocialBenefits.serviceBonus(base, 180), base::toString);
      assertEquals(base, SocialBenefits.vacationPay(base, 720), () -> "dos años dan 30 días de vacaciones: " + base);
    }
  }

  @Test
  void lasPrestacionesCrecenConLosDiasYSeSumanPorTramos() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 4);
    BigDecimal unPeso = BigDecimal.ONE;
    for (int i = 0; i < CASOS; i++) {
      BigDecimal base = salario(azar);
      int d1 = azar.nextInt(0, 720);
      int d2 = azar.nextInt(0, 720);
      BigDecimal juntos = SocialBenefits.severance(base, d1 + d2);
      BigDecimal porPartes = SocialBenefits.severance(base, d1).add(SocialBenefits.severance(base, d2));
      String caso = base + " por " + d1 + " + " + d2 + " días";
      assertTrue(juntos.subtract(porPartes).abs().compareTo(unPeso) <= 0, caso);
      assertTrue(juntos.compareTo(SocialBenefits.severance(base, d1)) >= 0, caso);
      assertTrue(SocialBenefits.vacationPay(base, d1 + d2).compareTo(SocialBenefits.vacationPay(base, d1)) >= 0, caso);
    }
  }

  @Test
  void elTotalDeLaLiquidacionEsLaSumaDeSusConceptos() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 5);
    int desdeAnio = WageParameters.firstKnownYear();
    int hastaAnio = WageParameters.lastKnownYear();
    for (int i = 0; i < 2_000; i++) {
      LocalDate ingreso = LocalDate.of(desdeAnio, 1, 1).plusDays(azar.nextInt((hastaAnio - desdeAnio + 1) * 365));
      LocalDate retiro = ingreso.plusDays(azar.nextInt(0, 3 * 365));
      if (retiro.getYear() > hastaAnio) {
        retiro = LocalDate.of(hastaAnio, 12, 31);
      }
      Settlement.Builder pedido = Settlement.builder(ingreso, retiro, salario(azar));
      if (azar.nextBoolean()) {
        pedido.dismissedWithoutJustCause(Contract.indefinite());
      }
      Settlement liquidacion = pedido.calculate();
      BigDecimal suma = BigDecimal.ZERO;
      for (SettlementItem item : liquidacion.items()) {
        assertTrue(item.amount().signum() >= 0, item::toString);
        suma = suma.add(item.amount());
      }
      assertEquals(suma, liquidacion.total(), liquidacion::toString);
    }
  }

  @Test
  void losAportesDelTrabajadorYElEmpleadorSumanElTotal() {
    SplittableRandom azar = new SplittableRandom(SEMILLA + 6);
    int desdeAnio = WageParameters.firstKnownYear();
    int hastaAnio = WageParameters.lastKnownYear();
    for (int i = 0; i < CASOS; i++) {
      YearMonth periodo = YearMonth.of(azar.nextInt(desdeAnio, hastaAnio + 1), azar.nextInt(1, 13));
      Contributions.Builder pedido = Contributions.builder(salario(azar), periodo);
      if (azar.nextBoolean()) {
        pedido.exemptEmployer();
      }
      Contributions aportes = pedido.calculate();
      BigDecimal trabajador = BigDecimal.ZERO;
      BigDecimal empleador = BigDecimal.ZERO;
      for (Contribution aporte : aportes.items()) {
        trabajador = trabajador.add(aporte.worker());
        empleador = empleador.add(aporte.employer());
      }
      assertEquals(trabajador, aportes.worker(), aportes::toString);
      assertEquals(empleador, aportes.employer(), aportes::toString);
      assertEquals(trabajador.add(empleador), aportes.total(), aportes::toString);
    }
  }
}
