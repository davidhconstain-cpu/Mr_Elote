package com.vivanetpay.app;

import com.vivanetpay.integration.android.LanAddresses.Candidate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LanIpWatcherTest {

    @Test
    void avisaUnaVezCuandoCambiaLaIpYCuandoSeRecupera() {
        AtomicReference<String> configured = new AtomicReference<>("192.168.110.138");
        AtomicReference<List<Candidate>> lan = new AtomicReference<>(List.of(new Candidate("192.168.110.138", "wlan0")));
        List<LanIpWatcher.Event> events = new ArrayList<>();
        LanIpWatcher w = new LanIpWatcher(configured::get, lan::get, events::add);

        w.check();
        assertThat(events).isEmpty();

        lan.set(List.of(new Candidate("192.168.1.25", "wlan0")));
        w.check();
        w.check();
        assertThat(events).containsExactly(new LanIpWatcher.Event.Changed("192.168.110.138", "192.168.1.25"));

        lan.set(List.of());
        w.check();
        assertThat(events.getLast()).isEqualTo(new LanIpWatcher.Event.NoNetwork("192.168.110.138"));

        // El usuario aplica la IP nueva desde Conectores
        lan.set(List.of(new Candidate("192.168.1.25", "wlan0")));
        configured.set("192.168.1.25");
        w.check();
        assertThat(events.getLast()).isEqualTo(new LanIpWatcher.Event.Restored("192.168.1.25"));
        assertThat(events).hasSize(3);
    }

    @Test
    void sinRecepcionEnLaWifiNoAvisaYUnFalloDeLecturaSeIgnora() {
        List<LanIpWatcher.Event> events = new ArrayList<>();
        new LanIpWatcher(() -> null, List::of, events::add).check();
        new LanIpWatcher(() -> "192.168.1.2", () -> { throw new IllegalStateException("x"); }, events::add).check();
        assertThat(events).isEmpty();
        assertThat(LanIpWatcher.evaluate("10.0.0.5", List.of(new Candidate("10.0.0.5", "eth0"),
                new Candidate("192.168.1.9", "wlan0")))).isNull();
    }
}
