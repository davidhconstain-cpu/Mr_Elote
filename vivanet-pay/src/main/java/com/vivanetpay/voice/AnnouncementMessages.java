package com.vivanetpay.voice;

import java.util.Locale;

/**
 * Frases en español según IDD §9.3. "Pago recibido" solo se usa para PAGO_CONFIRMADO (RN-003).
 */
public final class AnnouncementMessages {
    private AnnouncementMessages() {
    }

    private static final java.util.concurrent.atomic.AtomicInteger VARIANT = new java.util.concurrent.atomic.AtomicInteger();

    /** Con frases que se van turnando (para que los anuncios con personalidad no suenen siempre igual). */
    public static String build(AnnouncementRequest r, VoiceSettings settings) {
        return build(r, settings, VARIANT.getAndIncrement());
    }

    static String build(AnnouncementRequest r, VoiceSettings settings, int variant) {
        String entity = r.bank() != null ? r.bank() : "una entidad no identificada";
        String amount = r.amount() != null ? SpokenAmount.pesos(r.amount()) : null;
        String name = settings.includeSender() ? speakableName(r.sender()) : null;
        String sender = name != null ? " de " + name : "";
        return switch (r.kind()) {
            case PAGO_CONFIRMADO -> amount == null
                    ? (name != null ? "Pago recibido de " + name + " desde " + entity + "." : "Pago recibido desde " + entity + ".")
                    : settings.style().confirmed(name, amount, r.amount(), entity, variant);
            case POSIBLE_PAGO -> amount != null
                    ? "Nueva notificación de " + entity + " por " + amount + sender + ". Verifica el pago."
                    : "Nueva notificación de " + entity + sender + ". Verifica el pago.";
            case ALERTA_CONECTOR -> "Atención: la conexión de " + (r.sourceLabel() != null ? r.sourceLabel() : "un conector")
                    + " está desconectada.";
            case NONE -> "";
        };
    }

    /** Frase de ejemplo para «Probar voz» con el estilo elegido. */
    public static String sample(VoiceSettings settings) {
        return "Prueba de voz. " + settings.style().confirmed(settings.includeSender() ? "Ana Pérez" : null,
                SpokenAmount.pesos(125_000), 125_000, "Nequi", VARIANT.getAndIncrement());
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
