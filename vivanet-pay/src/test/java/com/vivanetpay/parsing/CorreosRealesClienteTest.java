package com.vivanetpay.parsing;

import com.vivanetpay.application.IngestionResult;
import com.vivanetpay.domain.EventSource;
import com.vivanetpay.domain.EventStatus;
import com.vivanetpay.domain.RawEvent;
import com.vivanetpay.integration.gmail.GmailSettings;
import com.vivanetpay.integration.gmail.GmailSettingsAccess;
import com.vivanetpay.support.TestApp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Correos reales que recibe un negocio cliente (12/2026), con nombres de pagadores cambiados.
 * Bancolombia envía desde {@code an.notificacionesbancolombia.com} y Nequi Negocios avisa las ventas por QR Bre-B.
 */
class CorreosRealesClienteTest {
    @TempDir
    Path dir;
    TestApp app;

    static final String BANCOLOMBIA = """
            ¡Listo!
            Todo salió bien con tus movimientos
            Bancolombia: Recibiste una transferencia por $44,000 de PEDRO LOPEZ en tu cuenta **4896, el 08/12/2026 a las 20:20. Si tienes dudas, hablemos: 018000931987. Siempre a tu lado.
            ¿Quieres ver el equilibrio de tus gastos y tus ingresos? Haz eso y mucho más desde Día a Día en nuestra app Mi Bancolombia.
            DESCUBRIR MÁS
            Esto es un mensaje automático. Por favor, no contestes. Estamos para ti en nuestros canales de atención.
            Gracias por elegirnos.
            """;

    static final String NEQUI_BREB = """
            Venta exitosa por $ 45.000
            Detalle de la venta
            Monto: $ 45.000
            Estado: Aprobada
            Fecha: 08/12/2026 22:30:41
            Pagador: CARLOS RUIZ
            Banco: Nequi
            Referencia: M23036261
            Número de transacción: 20261208345544001ENT810404192801075N
            Método de pago: QR Negocios Bre-B
            Si tienes dudas escribenos al chat dentro de la app Nequi Negocios, tocando el signo "?", en nuestra página web: www.nequi.com.co en el botón de 'Ayuda' o llama a la línea de atención: (+57) 300 600 0100, opción 5.
            Este es un correo automático, por favor no lo respondas. Si no te has registrado, ignora este correo electrónico.
            """;

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.ctx.close();
        }
    }

    private RawEvent mail(String id, String from, String subject, String text) {
        return RawEvent.builder(EventSource.GMAIL, "gmail-principal").externalEventId(id)
                .sourceTimestamp(app.clock.instant()).receivedAt(app.clock.instant()).subject(subject).sender(from)
                .headers(Map.of("Authentication-Results", authFor(from)))
                .rawText(text).build();
    }

    /** Cabecera como la que pone Gmail a un correo legítimo del dominio del remitente. */
    private static String authFor(String from) {
        String addr = from.contains("<") ? from.substring(from.indexOf('<') + 1, from.indexOf('>')) : from;
        String domain = addr.substring(addr.indexOf('@') + 1);
        return "mx.google.com; dkim=pass header.i=@" + domain + " header.s=s1 header.b=abc; spf=pass "
                + "(google.com: domain of " + addr + " designates 1.2.3.4 as permitted sender) smtp.mailfrom=" + addr
                + "; dmarc=pass (p=REJECT sp=REJECT dis=NONE) header.from=" + domain;
    }

    @Test
    void elFiltroDeGmailAceptaLosRemitentesDeLosBancos() {
        GmailSettings porDefecto = GmailSettings.from(Map.of(), dir);
        assertThat(porDefecto.query()).as("por defecto solo Nequi").isEqualTo("from:(nequi.com.co) newer_than:2d");
        assertThat(GmailSettingsAccess.allowed(porDefecto,
                "Alertas y Notificaciones <alertasynotificaciones@an.notificacionesbancolombia.com>")).isFalse();

        GmailSettings s = GmailSettings.from(Map.of("senders", "nequi.com.co, "
                + String.join(", ", GmailSettings.BANCOLOMBIA_SENDERS)), dir);
        assertThat(s.query()).contains("notificacionesbancolombia.com");
        assertThat(GmailSettingsAccess.allowed(s,
                "Alertas y Notificaciones <alertasynotificaciones@an.notificacionesbancolombia.com>")).isTrue();
        assertThat(GmailSettingsAccess.allowed(s, "notificaciones@nequi.com.co")).isTrue();
        assertThat(GmailSettingsAccess.allowed(s, "alertas@notificacionesbancolombia.com.evil.co")).isFalse();
    }

    @Test
    void transferenciaBancolombia() {
        app = TestApp.createReal(dir, Map.of());
        IngestionResult r = app.ctx.ingestionService().ingest(mail("m1",
                "Alertas y Notificaciones <alertasynotificaciones@an.notificacionesbancolombia.com>",
                "Alertas y Notificaciones", BANCOLOMBIA));
        assertThat(r.status()).as(String.valueOf(r)).isEqualTo(EventStatus.VALIDADO_POR_FUENTE);
        var tx = app.ctx.transactionRepository().findByEventId(r.eventId()).orElseThrow();
        assertThat(tx.amount()).isEqualTo(44_000L);
        assertThat(tx.sender()).isEqualToIgnoringCase("Pedro Lopez");
        assertThat(tx.bank()).isEqualTo("Bancolombia");
    }

    @Test
    void ventaQrBreBDeNequiNegocios() {
        app = TestApp.createReal(dir, Map.of());
        IngestionResult r = app.ctx.ingestionService().ingest(mail("m2", "notificaciones@nequi.com.co",
                "Detalle de tu venta por Bre-B", NEQUI_BREB));
        assertThat(r.status()).as(String.valueOf(r)).isEqualTo(EventStatus.VALIDADO_POR_FUENTE);
        var tx = app.ctx.transactionRepository().findByEventId(r.eventId()).orElseThrow();
        assertThat(tx.amount()).isEqualTo(45_000L);
        assertThat(tx.sender()).isEqualToIgnoringCase("Carlos Ruiz");
        assertThat(tx.reference()).isEqualToIgnoringCase("M23036261");
    }

    @Test
    void ventaBreBRechazadaNoEsPago() {
        app = TestApp.createReal(dir, Map.of());
        IngestionResult r = app.ctx.ingestionService().ingest(mail("m3", "notificaciones@nequi.com.co",
                "Detalle de tu venta por Bre-B", NEQUI_BREB.replace("Venta exitosa", "Venta rechazada")
                        .replace("Estado: Aprobada", "Estado: Rechazada")));
        assertThat(r.status().isConfirmed()).isFalse();
    }

    @Test
    void bancolombiaDesdeDominioFalsoNoSeConfirma() {
        app = TestApp.createReal(dir, Map.of());
        IngestionResult r = app.ctx.ingestionService().ingest(mail("m4",
                "Bancolombia <alertas@notificacionesbancolombia.com.evil.co>", "Alertas y Notificaciones", BANCOLOMBIA));
        assertThat(r.status().isConfirmed()).isFalse();
    }
}
