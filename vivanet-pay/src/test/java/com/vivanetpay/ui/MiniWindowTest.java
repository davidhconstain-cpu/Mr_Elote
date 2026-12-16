package com.vivanetpay.ui;

import com.vivanetpay.domain.EventStatus;
import com.vivanetpay.reporting.DashboardSummary;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Textos de la ventana pequeña de esquina (sin abrir JavaFX). */
class MiniWindowTest {

    @Test
    void muestraTotalUltimoPagoYPendientes() {
        DashboardSummary s = new DashboardSummary(LocalDate.of(2025, 3, 1), 340000, 3, 0, 0, 2, List.of(),
                UiTestData.row(7, "Nequi", 40000L, "Cliente Prueba", EventStatus.ANUNCIADO),
                Instant.parse("2025-03-01T20:00:00Z"));
        MiniWindow.Lines l = MiniWindow.Lines.of(s);
        assertThat(l.total()).isEqualTo("$340.000");
        assertThat(l.count()).contains("3 movimientos");
        assertThat(l.last()).isEqualTo("Último: $40.000 · Cliente Prueba · 10:30"); // 15:30 UTC = 10:30 Bogotá
        assertThat(l.pending()).isEqualTo("⚠ 2 pagos por verificar");
    }

    @Test
    void sinMovimientosNiPendientes() {
        DashboardSummary s = new DashboardSummary(LocalDate.of(2025, 3, 1), 0, 0, 0, 0, 0, List.of(), null,
                Instant.parse("2025-03-01T20:00:00Z"));
        MiniWindow.Lines l = MiniWindow.Lines.of(s);
        assertThat(l.total()).isEqualTo("$0");
        assertThat(l.last()).isEqualTo("Sin pagos hoy todavía");
        assertThat(l.pending()).isEmpty();
        assertThat(MiniWindow.Lines.of(null).count()).isEqualTo("Cargando…");
    }

    @Test
    void marcaElUltimoSiEstaPorVerificar() {
        DashboardSummary s = new DashboardSummary(LocalDate.of(2025, 3, 1), 0, 0, 5000, 1, 1, List.of(),
                UiTestData.row(8, "Nequi", 5000L, null, EventStatus.PENDIENTE_REVISION), Instant.parse("2025-03-01T20:00:00Z"));
        assertThat(MiniWindow.Lines.of(s).last()).isEqualTo("Último: $5.000 · 10:30 (por verificar)");
        assertThat(MiniWindow.Lines.of(s).pending()).isEqualTo("⚠ 1 pago por verificar");
    }
}
