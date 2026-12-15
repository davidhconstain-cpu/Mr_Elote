package com.vivanetpay.voice;

import java.util.List;

/**
 * Estilo de las frases de pago confirmado. Solo cambia los pagos CONFIRMADOS: los posibles pagos siempre usan la
 * frase neutra con "Verifica el pago" y nunca celebran (RN-003).
 * En las plantillas: {N} = nombre de quien paga, {A} = monto en palabras, {E} = entidad (Nequi, Bancolombia…).
 */
public enum VoiceStyle {
    FORMAL("Formal", "",
            List.of("Pago recibido de {N} por {A} desde {E}."),
            List.of("Pago recibido por {A} desde {E}.")),
    ALEGRE("Alegre", "¡Uy, venta grande! ",
            List.of("¡Llegó plata! {A} de {N} por {E}.", "¡Qué bien! {N} te pagó {A} por {E}.",
                    "¡Listo! Entraron {A} de {N} por {E}."),
            List.of("¡Llegó plata! {A} por {E}.", "¡Qué bien! Entraron {A} por {E}.",
                    "¡Listo! Recibiste {A} por {E}.")),
    PAISA("Paisa", "¡Ave María, qué ventica! ",
            List.of("¡Eso, pues! {N} te mandó {A} por {E}.", "¡Ay, qué belleza! Cayeron {A} de {N} por {E}.",
                    "¡Bien pueda! Entraron {A} de {N} por {E}."),
            List.of("¡Eso, pues! Cayeron {A} por {E}.", "¡Ay, qué belleza! Entraron {A} por {E}.",
                    "¡Bien pueda! Llegaron {A} por {E}.")),
    COSTENO("Costeño", "¡Ajá, y esa venta tan grande! ",
            List.of("¡Ajá, llegó la plata! {N} te mandó {A} por {E}.", "¡Qué nota! Cayeron {A} de {N} por {E}.",
                    "¡Eche, qué bacano! Entraron {A} de {N} por {E}."),
            List.of("¡Ajá, llegó la plata! {A} por {E}.", "¡Qué nota! Cayeron {A} por {E}.",
                    "¡Eche, qué bacano! Entraron {A} por {E}."));

    /** Desde este monto (en pesos) los estilos con personalidad celebran la venta grande. */
    public static final long BIG_SALE = 500_000;

    private final String label;
    private final String bigSalePrefix;
    private final List<String> withName;
    private final List<String> withoutName;

    VoiceStyle(String label, String bigSalePrefix, List<String> withName, List<String> withoutName) {
        this.label = label;
        this.bigSalePrefix = bigSalePrefix;
        this.withName = withName;
        this.withoutName = withoutName;
    }

    public String label() {
        return label;
    }

    /** Frase de pago confirmado; {@code variant} elige entre las variantes (para que no suene repetitivo). */
    String confirmed(String name, String amountWords, long amount, String entity, int variant) {
        List<String> options = name != null ? withName : withoutName;
        String phrase = options.get(Math.floorMod(variant, options.size()))
                .replace("{N}", name == null ? "" : name).replace("{A}", amountWords).replace("{E}", entity);
        phrase = capitalizeSentences(phrase);
        return amount >= BIG_SALE && !bigSalePrefix.isEmpty() ? bigSalePrefix + phrase : phrase;
    }

    /** Mayúscula al empezar y después de "! " (p. ej. "¡Llegó plata! Cuarenta mil…"). */
    private static String capitalizeSentences(String p) {
        StringBuilder sb = new StringBuilder(p);
        boolean start = true;
        for (int i = 0; i < sb.length(); i++) {
            char c = sb.charAt(i);
            if (Character.isLetter(c)) {
                if (start) {
                    sb.setCharAt(i, Character.toUpperCase(c));
                }
                start = false;
            } else if (c == '!' || c == '.') {
                start = true;
            }
        }
        return sb.toString();
    }

    /** Lee el nombre guardado; si no se reconoce, FORMAL. */
    public static VoiceStyle parse(String s) {
        if (s != null) {
            for (VoiceStyle v : values()) {
                if (v.name().equalsIgnoreCase(s.strip())) {
                    return v;
                }
            }
        }
        return FORMAL;
    }
}
