package com.vivanetpay.voice;

import com.vivanetpay.domain.CopAmount;

import java.util.Locale;

/**
 * Frases en español según IDD §9.3. "Pago recibido" solo se usa para PAGO_CONFIRMADO (RN-003).
 */
public final class AnnouncementMessages {
    private AnnouncementMessages() {
    }

    public static String build(AnnouncementRequest r, VoiceSettings settings) {
        String entity = r.bank() != null ? r.bank() : "una entidad no identificada";
        String amount = r.amount() != null ? CopAmount.group(r.amount()) + " pesos" : null;
        String name = settings.includeSender() ? speakableName(r.sender()) : null;
        String sender = name != null ? " de " + name : "";
        return switch (r.kind()) {
            case PAGO_CONFIRMADO -> name != null
                    ? "Pago recibido de " + name + " por " + amount + " desde " + entity + "."
                    : "Pago recibido por " + amount + " desde " + entity + ".";
            case POSIBLE_PAGO -> amount != null
                    ? "Nueva notificación de " + entity + " por " + amount + sender + ". Verifica el pago."
                    : "Nueva notificación de " + entity + sender + ". Verifica el pago.";
            case ALERTA_CONECTOR -> "Atención: la conexión de " + (r.sourceLabel() != null ? r.sourceLabel() : "un conector")
                    + " está desconectada.";
            case NONE -> "";
        };
    }

    /** Longitud máxima del nombre que se lee en voz alta. */
    static final int MAX_NAME = 40;

    /**
     * Nombre apto para leer en voz alta: solo letras, espacios, apóstrofo, punto y guion; en formato "Nombre
     * Apellido" (los motores leen las MAYÚSCULAS como siglas); recortado. Null si no queda nada legible.
     */
    static String speakableName(String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.replaceAll("[^\\p{L}\\s'.-]", " ").replaceAll("\\s+", " ").strip();
        if (clean.isEmpty()) {
            return null;
        }
        if (clean.length() > MAX_NAME) {
            int cut = clean.lastIndexOf(' ', MAX_NAME);
            clean = clean.substring(0, cut > 0 ? cut : MAX_NAME).strip();
        }
        StringBuilder sb = new StringBuilder(clean.length());
        for (String w : clean.split(" ")) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            String lw = w.toLowerCase(Locale.of("es", "CO"));
            sb.append(lw.isEmpty() ? lw : Character.toUpperCase(lw.charAt(0)) + lw.substring(1));
        }
        return sb.toString();
    }
}
