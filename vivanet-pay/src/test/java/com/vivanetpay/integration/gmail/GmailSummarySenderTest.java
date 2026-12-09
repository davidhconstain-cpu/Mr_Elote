package com.vivanetpay.integration.gmail;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GmailSummarySenderTest {
    @Test
    void armaUnCorreoDeTextoUtf8() {
        String mime = GmailSummarySender.mime("dueno@ejemplo.com", "Resumen: $50.000 — Tienda Doña Ana",
                "Línea 1\nLínea 2 ñ");
        assertThat(mime).startsWith("To: dueno@ejemplo.com\r\nSubject: =?UTF-8?B?")
                .contains("Content-Type: text/plain; charset=UTF-8").doesNotContain("Doña");
        String subject = mime.lines().filter(l -> l.startsWith("Subject: ")).findFirst().orElseThrow();
        assertThat(new String(Base64.getDecoder().decode(subject.substring(19, subject.length() - 2)),
                StandardCharsets.UTF_8)).isEqualTo("Resumen: $50.000 — Tienda Doña Ana");
        String body = mime.substring(mime.indexOf("\r\n\r\n") + 4);
        assertThat(new String(Base64.getMimeDecoder().decode(body), StandardCharsets.UTF_8))
                .isEqualTo("Línea 1\r\nLínea 2 ñ");
    }

    @Test
    void rechazaInyeccionDeCabeceras() {
        assertThatThrownBy(() -> GmailSummarySender.mime("a@b.co\r\nBcc: x@y.co", "s", "b"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(GmailSummarySender.mime("a@b.co", "asunto\r\nBcc: x@y.co", "b")).doesNotContain("Bcc:");
    }

    @Test
    void usaSoloElPermisoDeEnvioYTokensAparte() {
        assertThat(GmailSummarySender.SEND_SCOPE).isEqualTo("https://www.googleapis.com/auth/gmail.send");
        assertThat(GmailSummarySender.STORE_PREFIX).doesNotStartWith("gmail.");
    }
}
