package com.vivanetpay.app;

import com.vivanetpay.integration.android.LanAddresses;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Vigila que la IP LAN en la que escucha el receptor Android siga siendo del computador. Si el router le dio otra
 * (cambio de red, reinicio, apagón), avisa UNA vez con la IP nueva para que el usuario la aplique y actualice la URL
 * de MacroDroid; cuando la IP configurada vuelve, avisa que todo regresó a la normalidad.
 * <p>
 * No cambia la configuración por su cuenta: escuchar automáticamente en cualquier red a la que se conecte el equipo
 * (p. ej. una Wi‑Fi pública) expondría el receptor. La decisión queda en el usuario.
 */
public final class LanIpWatcher {

    /** Resultado de una revisión. */
    public sealed interface Event {
        /** La IP configurada ya no está en el equipo y hay otra IP privada disponible. */
        record Changed(String oldIp, String newIp) implements Event {
        }

        /** La IP configurada ya no está y el equipo no tiene ninguna red privada. */
        record NoNetwork(String oldIp) implements Event {
        }

        /** Tras un aviso, la IP configurada volvió a estar disponible (o el usuario aplicó la nueva). */
        record Restored(String ip) implements Event {
        }
    }

    private final Supplier<String> configuredIp;
    private final Supplier<List<LanAddresses.Candidate>> detect;
    private final Consumer<Event> listener;
    private Event lastNotified;

    public LanIpWatcher(Supplier<String> configuredIp, Supplier<List<LanAddresses.Candidate>> detect,
                        Consumer<Event> listener) {
        this.configuredIp = Objects.requireNonNull(configuredIp);
        this.detect = Objects.requireNonNull(detect);
        this.listener = Objects.requireNonNull(listener);
    }

    /** Decide sin efectos: null = todo bien (o el receptor no escucha en la Wi‑Fi). */
    public static Event evaluate(String configured, List<LanAddresses.Candidate> current) {
        if (configured == null) {
            return null;
        }
        if (current.stream().anyMatch(c -> c.ip().equals(configured))) {
            return null;
        }
        return current.isEmpty() ? new Event.NoNetwork(configured)
                : new Event.Changed(configured, current.getFirst().ip());
    }

    /** Una revisión; avisa solo cuando el resultado cambia respecto del último aviso. */
    public synchronized void check() {
        String configured;
        List<LanAddresses.Candidate> current;
        try {
            configured = configuredIp.get();
            current = detect.get();
        } catch (RuntimeException e) {
            return; // una lectura fallida de interfaces no es un cambio de IP
        }
        Event now = evaluate(configured, current);
        if (Objects.equals(now, lastNotified)) {
            return;
        }
        if (now == null) {
            if (lastNotified != null && configured != null) {
                listener.accept(new Event.Restored(configured));
            }
        } else {
            listener.accept(now);
        }
        lastNotified = now;
    }
}
