package com.vivanetpay.cash;

import com.vivanetpay.domain.EventSource;
import com.vivanetpay.domain.RawEvent;
import com.vivanetpay.support.TestApp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashShiftServiceTest {
    @TempDir
    Path dir;
    TestApp app;
    CashShiftService cash;
    int seq;

    @BeforeEach
    void setUp() {
        app = TestApp.createReal(dir, Map.of());
        cash = app.ctx.cashShiftService();
    }

    @AfterEach
    void tearDown() {
        app.ctx.close();
    }

    /** Pago confirmado (Nequi autenticado). */
    private void pago(String nombre, String valor) {
        RawEvent e = RawEvent.builder(EventSource.ANDROID_NEQUI, "android-principal").externalEventId("e" + (++seq))
                .sourceTimestamp(app.clock.instant()).receivedAt(app.clock.instant()).sender("com.nequi.MobileApp")
                .headers(Map.of("webhook.auth", "token")).rawText(nombre + " te envió $" + valor).build();
        assertThat(app.ctx.ingestionService().ingest(e).status().isConfirmed()).isTrue();
        app.clock.advance(Duration.ofMinutes(1));
    }

    @Test
    void turnoCompletoConCuadre() {
        pago("ANTES DEL TURNO", "99.000"); // no cuenta
        CashShift s = cash.open("  Juan  ", "operador");
        assertThat(s.cashier()).isEqualTo("Juan");
        assertThat(s.isOpen()).isTrue();
        assertThatThrownBy(() -> cash.open("María", "operador")).hasMessageContaining("Ya hay un turno abierto de Juan");

        pago("ANA", "50.000");
        pago("BETO", "20.000");
        var live = cash.live().orElseThrow();
        assertThat(live.totals().confirmedCount()).isEqualTo(2);
        assertThat(live.totals().confirmedTotal()).isEqualTo(70_000);

        CashShift closed = cash.close(s.id(), 100_000L, "faltó un pago", "operador");
        assertThat(closed.isOpen()).isFalse();
        assertThat(closed.confirmedTotal()).isEqualTo(70_000);
        assertThat(closed.confirmedCount()).isEqualTo(2);
        assertThat(closed.difference()).isEqualTo(30_000);
        assertThat(cash.current()).isEmpty();
        assertThatThrownBy(() -> cash.close(s.id(), null, null, "operador")).hasMessageContaining("ya estaba cerrado");

        pago("CARLOS", "10.000");
        assertThat(cash.recentClosed(10)).singleElement().satisfies(r ->
                assertThat(r.confirmedTotal()).as("los totales del cierre quedan fijos").isEqualTo(70_000));
        assertThat(cash.closedOn(LocalDate.of(2026, 11, 22))).hasSize(1);
        assertThat(cash.closedOn(LocalDate.of(2026, 11, 23))).isEmpty();

        String text = CashShiftService.summaryText(closed, "Tienda Ana");
        assertThat(text).contains("CIERRE DE CAJA — Tienda Ana", "Cajero: Juan", "2 por $70.000",
                "Registrado por el cajero: $100.000", "FALTAN $30.000", "Observación: faltó un pago");
    }

    @Test
    void cuadreSinDiferenciaYSinRegistro() {
        CashShift s = cash.open("Juan", "op");
        pago("ANA", "15.000");
        CashShift ok = cash.close(s.id(), 15_000L, null, "op");
        assertThat(CashShiftService.summaryText(ok, "")).contains("Cuadre: OK");

        CashShift s2 = cash.open("María", "op");
        CashShift sinRegistro = cash.close(s2.id(), null, " ", "op");
        assertThat(sinRegistro.difference()).isNull();
        assertThat(sinRegistro.note()).isNull();
        assertThat(sinRegistro.confirmedTotal()).isZero();
        assertThat(CashShiftService.summaryText(sinRegistro, null)).doesNotContain("Cuadre");
    }

    @Test
    void validaNombreYValor() {
        assertThatThrownBy(() -> cash.open("   ", "op")).hasMessageContaining("nombre");
        CashShift s = cash.open("x".repeat(80), "op");
        assertThat(s.cashier()).hasSize(CashShiftService.MAX_NAME);
        assertThatThrownBy(() -> cash.close(s.id(), -1L, null, "op")).hasMessageContaining("no es válido");
    }
}
