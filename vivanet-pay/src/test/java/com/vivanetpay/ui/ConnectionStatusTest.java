package com.vivanetpay.ui;

import com.vivanetpay.domain.ConnectorState;
import com.vivanetpay.domain.ConnectorStatus;
import com.vivanetpay.domain.ConnectorType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Resumen de conexión de la barra lateral, el Tablero y la ventana pequeña. */
class ConnectionStatusTest {

    private static ConnectorState st(ConnectorStatus s) {
        return new ConnectorState("gmail", ConnectorType.GMAIL, s, "", Instant.EPOCH, Instant.EPOCH);
    }

    @Test
    void conectadoMuestraCadaCuantoRevisa() {
        ConnectionStatus c = ConnectionStatus.of(List.of(st(ConnectorStatus.CONECTADO)), 20);
        assertThat(c.ok()).isTrue();
        assertThat(c.title()).isEqualTo("Conectado");
        assertThat(c.detail()).isEqualTo("Nequi Negocios · revisa cada 20 s");
    }

    @Test
    void problemasSeMarcanComoNoOk() {
        assertThat(ConnectionStatus.of(List.of(st(ConnectorStatus.REQUIERE_AUTORIZACION)), 20).title())
                .isEqualTo("Requiere autorización");
        assertThat(ConnectionStatus.of(List.of(st(ConnectorStatus.PAUSADO)), 20).title()).isEqualTo("En pausa");
        assertThat(ConnectionStatus.of(List.of(), 20).ok()).isFalse();
    }
}
