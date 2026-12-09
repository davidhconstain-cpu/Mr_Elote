package com.vivanetpay.integration.gmail;

/** Acceso de pruebas al filtro de remitentes (paquete privado). */
public final class GmailSettingsAccess {
    private GmailSettingsAccess() {
    }

    public static boolean allowed(GmailSettings s, String from) {
        return s.senderAllowed(from);
    }
}
