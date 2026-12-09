package com.vivanetpay.summary;

import java.io.IOException;

/** Envío del resumen diario por correo (implementado con el Gmail del negocio, permiso solo de envío). */
public interface SummaryMailer {
    /** @return true si ya hay autorización guardada para enviar. */
    boolean isAuthorized();

    /** Abre el navegador para autorizar el envío (bloqueante, fuera del hilo de UI). */
    void authorize() throws IOException;

    /** Quita la autorización de envío. */
    void revoke() throws IOException;

    /** Envía un correo de texto plano. */
    void send(String to, String subject, String body) throws IOException;
}
