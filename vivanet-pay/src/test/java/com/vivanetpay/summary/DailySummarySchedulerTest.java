package com.vivanetpay.summary;

import com.vivanetpay.domain.EventSource;
import com.vivanetpay.domain.RawEvent;
import com.vivanetpay.support.TestApp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DailySummarySchedulerTest {
    @TempDir
    Path dir;
    TestApp app;
    FakeMailer mailer;
    DailySummaryScheduler scheduler;

    static final class FakeMailer implements SummaryMailer {
        boolean authorized = true;
        boolean fail;
        final List<String[]> sent = new ArrayList<>();

        @Override
        public boolean isAuthorized() {
            return authorized;
        }

        @Override
        public void authorize() {
            authorized = true;
        }

        @Override
        public void revoke() {
            authorized = false;
        }

        @Override
        public void send(String to, String subject, String body) throws IOException {
            if (fail) {
                throw new IOException("sin red");
            }
            sent.add(new String[]{to, subject, body});
        }
    }

    @BeforeEach
    void setUp() {
        // 10:00 en Bogotá del 22-nov
        app = TestApp.createReal(dir, Map.of()); // T0 = 10:00 en Bogotá
        mailer = new FakeMailer();
        scheduler = new DailySummaryScheduler(app.ctx.settingsRepository(), app.ctx.dailySummaryService(),
                () -> mailer, app.clock);
    }

    @AfterEach
    void tearDown() {
        app.ctx.close();
    }

    private void pago(String id, String nombre, String valor) {
        app.ctx.ingestionService().ingest(RawEvent.builder(EventSource.ANDROID_NEQUI, "android-principal")
                .externalEventId(id).sourceTimestamp(app.clock.instant()).receivedAt(app.clock.instant())
                .sender("com.nequi.MobileApp").headers(Map.of("webhook.auth", "token"))
                .rawText(nombre + " te envió $" + valor).build());
    }

    @Test
    void enviaUnaVezAlDiaALaHoraConfigurada() {
        scheduler.save(true, "dueno@ejemplo.com", LocalTime.of(21, 0), "Tienda Ana");
        pago("1", "ANA", "50.000");
        assertThat(scheduler.tick()).as("10:00, antes de la hora").isInstanceOf(DailySummaryScheduler.Outcome.Nothing.class);

        app.clock.set(Instant.parse("2026-11-23T02:01:00Z")); // 21:01 del 22-nov
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.Sent.class);
        assertThat(mailer.sent).singleElement().satisfies(m -> {
            assertThat(m[0]).isEqualTo("dueno@ejemplo.com");
            assertThat(m[1]).contains("domingo 22 de noviembre de 2026", "Tienda Ana", "$50.000");
            assertThat(m[2]).contains("RESUMEN DEL DÍA — Tienda Ana", "Transferencias confirmadas: 1 por $50.000",
                    "Nequi", "Pago más grande: $50.000", "No se cerraron turnos hoy", "Todo en orden");
        });
        app.clock.advance(Duration.ofMinutes(30));
        assertThat(scheduler.tick()).as("no se repite el mismo día").isInstanceOf(DailySummaryScheduler.Outcome.Nothing.class);
        assertThat(mailer.sent).hasSize(1);
    }

    @Test
    void siElEquipoEstuvoApagadoEnviaSoloElUltimoDiaPendiente() {
        scheduler.save(true, "dueno@ejemplo.com", LocalTime.of(21, 0), "");
        app.clock.set(Instant.parse("2026-11-25T13:00:00Z")); // 08:00 del 25: pendiente el del 24
        assertThat(scheduler.tick()).isInstanceOfSatisfying(DailySummaryScheduler.Outcome.Sent.class,
                s -> assertThat(s.day()).isEqualTo(LocalDate.of(2026, 11, 24)));
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.Nothing.class);
        assertThat(mailer.sent).hasSize(1);
    }

    @Test
    void sinAutorizacionOFalloReintentaCada15Minutos() {
        scheduler.save(true, "dueno@ejemplo.com", LocalTime.of(9, 0), "");
        mailer.authorized = false;
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.NotAuthorized.class);
        mailer.authorized = true;
        mailer.fail = true;
        app.clock.advance(Duration.ofMinutes(16));
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.Failed.class);
        mailer.fail = false;
        app.clock.advance(Duration.ofMinutes(5));
        assertThat(scheduler.tick()).as("espera el reintento").isInstanceOf(DailySummaryScheduler.Outcome.Nothing.class);
        app.clock.advance(Duration.ofMinutes(11));
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.Sent.class);
    }

    @Test
    void apagadoNoEnviaYEnviarAhoraFunciona() {
        scheduler.save(false, "dueno@ejemplo.com, socio@ejemplo.com; malo@", LocalTime.of(9, 0), "");
        assertThat(scheduler.config().to()).containsExactly("dueno@ejemplo.com", "socio@ejemplo.com");
        assertThat(scheduler.tick()).isInstanceOf(DailySummaryScheduler.Outcome.Nothing.class);
        assertThat(scheduler.sendNow(LocalDate.of(2026, 11, 22))).isInstanceOf(DailySummaryScheduler.Outcome.Sent.class);
        assertThat(mailer.sent).hasSize(2);
        assertThatThrownBy(() -> scheduler.save(true, "no-es-correo", LocalTime.NOON, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void incluyeCierresYPendientes() {
        var shift = app.ctx.cashShiftService().open("Juan", "op");
        pago("1", "ANA", "30.000");
        app.clock.advance(Duration.ofMinutes(1));
        app.ctx.cashShiftService().close(shift.id(), 40_000L, null, "op");
        String text = app.ctx.dailySummaryService().today().text("");
        assertThat(text).contains("Juan", "FALTAN $10.000", "Faltante en el turno de Juan: $10.000")
                .doesNotContain("Todo en orden");
    }
}
