package com.vivanetpay.cash;

import com.vivanetpay.domain.AppTime;
import com.vivanetpay.domain.EventSource;
import com.vivanetpay.domain.RawEvent;
import com.vivanetpay.support.TestApp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CashAutoCloseTest {
    @TempDir
    Path dir;
    TestApp app;
    CashShiftService cash;
    CashAutoClose auto;
    int seq;

    @BeforeEach
    void setUp() {
        app = TestApp.createReal(dir, Map.of()); // reloj: 2026-11-22 10:00 Bogotá
        cash = app.ctx.cashShiftService();
        auto = app.ctx.cashAutoClose();
    }

    @AfterEach
    void tearDown() {
        app.ctx.close();
    }

    private static Instant bogota(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 11, day, hour, minute).atZone(AppTime.BOGOTA).toInstant();
    }

    private void irA(Instant t) {
        app.clock.advance(Duration.between(app.clock.instant(), t));
    }

    private void pago(String nombre, String valor) {
        RawEvent e = RawEvent.builder(EventSource.ANDROID_NEQUI, "android-principal").externalEventId("e" + (++seq))
                .sourceTimestamp(app.clock.instant()).receivedAt(app.clock.instant()).sender("com.nequi.MobileApp")
                .headers(Map.of("webhook.auth", "token")).rawText(nombre + " te envió $" + valor).build();
        assertThat(app.ctx.ingestionService().ingest(e).status().isConfirmed()).isTrue();
    }

    @Test
    void porDefectoCierraALasTresDeLaMadrugada() {
        assertThat(auto.config()).isEqualTo(new CashAutoClose.Config(true, LocalTime.of(3, 0)));
        CashShift s = cash.open("Juan", "operador");
        pago("ANA", "50.000");

        irA(bogota(22, 23, 0));
        assertThat(auto.tick()).as("antes de las 3:00 no se cierra").isEmpty();
        irA(bogota(23, 2, 0));
        pago("BETO", "20.000");
        irA(bogota(23, 2, 59));
        assertThat(auto.tick()).isEmpty();

        irA(bogota(23, 3, 0));
        CashShift closed = auto.tick().orElseThrow();
        assertThat(closed.id()).isEqualTo(s.id());
        assertThat(closed.closedAt()).isEqualTo(bogota(23, 3, 0));
        assertThat(closed.confirmedTotal()).isEqualTo(70_000);
        assertThat(closed.declaredTotal()).as("sin cuadre del cajero").isNull();
        assertThat(closed.note()).isEqualTo("Cierre automático a las 03:00");
        assertThat(cash.current()).isEmpty();
        assertThat(auto.tick()).as("no hay nada más que cerrar").isEmpty();
    }

    @Test
    void siElEquipoEstabaApagadoCierraAlVolverConLaHoraLimite() {
        cash.open("Juan", "operador");
        irA(bogota(23, 2, 30));
        pago("ANA", "30.000");
        irA(bogota(23, 4, 0));
        pago("DESPUES DEL CIERRE", "99.000"); // llegó después de las 3:00: no es del turno
        irA(bogota(23, 9, 15));

        CashShift closed = auto.tick().orElseThrow();
        assertThat(closed.closedAt()).isEqualTo(bogota(23, 3, 0));
        assertThat(closed.confirmedTotal()).isEqualTo(30_000);
    }

    @Test
    void turnoAbiertoDespuesDeLaHoraLimiteSigueHastaElOtroDia() {
        irA(bogota(23, 3, 10));
        cash.open("María", "operador");
        irA(bogota(23, 22, 0));
        assertThat(auto.tick()).isEmpty();
        irA(bogota(24, 3, 0));
        assertThat(auto.tick()).isPresent();
    }

    @Test
    void desactivadoOConOtraHora() {
        cash.open("Juan", "operador");
        auto.save(false, LocalTime.of(3, 0));
        irA(bogota(23, 5, 0));
        assertThat(auto.tick()).isEmpty();
        assertThat(cash.current()).isPresent();

        auto.save(true, LocalTime.of(6, 0));
        assertThat(auto.tick()).as("todavía no son las 6:00").isEmpty();
        irA(bogota(23, 6, 0));
        assertThat(auto.tick().orElseThrow().note()).isEqualTo("Cierre automático a las 06:00");
    }
}
