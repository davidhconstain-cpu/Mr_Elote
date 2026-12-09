package com.vivanetpay.integration.gmail;

import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.Message;
import com.vivanetpay.security.SecretStore;
import com.vivanetpay.summary.SummaryMailer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Envía el resumen diario desde el Gmail del negocio. Es el ÚNICO lugar con permiso de envío
 * ({@code gmail.send}): autorización y tokens separados de la lectura de pagos, que sigue siendo de solo lectura.
 * No lee, borra ni modifica correos.
 */
public final class GmailSummarySender implements SummaryMailer {
    static final String SEND_SCOPE = GmailScopes.GMAIL_SEND;
    static final String STORE_PREFIX = "gmail-envio-resumen.";
    private static final Pattern SAFE_EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private final GoogleGmailAuth auth;

    public GmailSummarySender(Path clientSecretsPath, SecretStore secrets) {
        this.auth = new GoogleGmailAuth(clientSecretsPath, secrets, STORE_PREFIX, SEND_SCOPE);
    }

    @Override
    public boolean isAuthorized() {
        return auth.hasCredentials();
    }

    @Override
    public void authorize() throws IOException {
        auth.authorizeService();
    }

    @Override
    public void revoke() throws IOException {
        auth.revoke();
    }

    @Override
    public void send(String to, String subject, String body) throws IOException {
        Message m = new Message().setRaw(Base64.getUrlEncoder().encodeToString(
                mime(to, subject, body).getBytes(StandardCharsets.US_ASCII)));
        try {
            auth.openService().users().messages().send("me", m).execute();
        } catch (GoogleJsonResponseException e) {
            int code = e.getStatusCode();
            throw new IOException(code == 401 || code == 403
                    ? "Gmail no autorizó el envío; vuelve a pulsar «Autorizar envío»"
                    : "Gmail respondió " + code);
        }
    }

    /** Mensaje MIME de texto plano UTF-8 (base64) con asunto codificado RFC 2047. Valida el destinatario. */
    static String mime(String to, String subject, String body) {
        if (to == null || !SAFE_EMAIL.matcher(to).matches()) {
            throw new IllegalArgumentException("Correo de destino inválido");
        }
        Base64.Encoder b64 = Base64.getEncoder();
        String subj = "=?UTF-8?B?" + b64.encodeToString(subject.replaceAll("[\\r\\n]", " ")
                .getBytes(StandardCharsets.UTF_8)) + "?=";
        String encodedBody = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(body.replace("\r\n", "\n").replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8));
        return "To: " + to + "\r\n"
                + "Subject: " + subj + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + encodedBody + "\r\n";
    }
}
