package com.vivanetpay.ui.view;

import com.vivanetpay.domain.EventStatus;
import com.vivanetpay.ui.UiTestData;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Textos de la tarjeta "Último movimiento recibido" del Tablero. */
class DashboardLastMovementTest {

    @Test
    void detalleConEntidadHoraYEstado() {
        String t = DashboardScreen.lastDetailText(UiTestData.row(1, "Nequi", 40000L, "Cliente Prueba", EventStatus.ANUNCIADO));
        assertThat(t).startsWith("Nequi · 10:30:00 · ").contains("Confirmado");
    }

    @Test
    void soloLaHoraLocal() {
        assertThat(DashboardScreen.hour(Instant.parse("2025-03-01T15:30:05Z"))).isEqualTo("10:30:05");
    }
}
