package com.vivanetpay.ui;

import com.vivanetpay.domain.ConnectorState;
import com.vivanetpay.domain.ConnectorStatus;

import java.util.List;

/**
 * Resumen de la conexión para la barra lateral, el Tablero y la ventana pequeña (función pura, se prueba sin JavaFX).
 *
 * @param ok     true si todo está recibiendo pagos
 * @param title  "Conectado", "En pausa", "Requiere autorización"…
 * @param detail línea secundaria, p. ej. "Nequi Negocios · revisa cada 20 s"
 */
public record ConnectionStatus(boolean ok, String title, String detail) {

    public static ConnectionStatus of(List<ConnectorState> states, int pollSeconds) {
        String every = "Nequi Negocios · revisa cada " + pollSeconds + " s";
        if (states == null || states.isEmpty()) {
            return new ConnectionStatus(false, "Sin conexión", "No hay conectores activos");
        }
        for (ConnectorState s : states) {
            if (s.status() == ConnectorStatus.PAUSADO) {
                return new ConnectionStatus(false, "En pausa", "La captura de pagos está detenida");
            }
        }
        for (ConnectorState s : states) {
            if (s.status().needsAttention()) {
                return new ConnectionStatus(false, s.status().label(), "Nequi Negocios · revisa Conectores");
            }
        }
        boolean connected = states.stream().anyMatch(s -> s.status() == ConnectorStatus.CONECTADO);
        return connected ? new ConnectionStatus(true, "Conectado", every)
                : new ConnectionStatus(false, states.get(0).status().label(), every);
    }
}
