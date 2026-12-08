package com.vivanetpay.voice;

import java.util.Locale;
import java.util.Objects;

/**
 * Voz instalada en el sistema.
 *
 * @param name    nombre exacto del motor (p. ej. "Microsoft Sabina Desktop"); es lo que se guarda en la configuración
 * @param culture idioma/región, p. ej. "es-MX" (puede ser vacío)
 * @param gender  "Female", "Male" o vacío
 */
public record VoiceOption(String name, String culture, String gender) {
    public VoiceOption {
        Objects.requireNonNull(name, "name");
        culture = culture == null ? "" : culture;
        gender = gender == null ? "" : gender;
    }

    /** @return true si la voz es en español. */
    public boolean spanish() {
        return culture.toLowerCase(Locale.ROOT).startsWith("es");
    }

    /** Texto para mostrar en la lista, en español claro. */
    public String label() {
        String g = switch (gender.toLowerCase(Locale.ROOT)) {
            case "female" -> "mujer";
            case "male" -> "hombre";
            default -> "";
        };
        String region = switch (culture.toLowerCase(Locale.ROOT)) {
            case "es-co" -> "español de Colombia";
            case "es-mx" -> "español de México";
            case "es-es" -> "español de España";
            case "es-us" -> "español de EE. UU.";
            case "en-us" -> "inglés de EE. UU.";
            case "en-gb" -> "inglés británico";
            default -> culture.isEmpty() ? "" : culture;
        };
        String extra = String.join(", ", java.util.stream.Stream.of(region, g).filter(s -> !s.isEmpty()).toList());
        String shortName = name.replaceFirst("^Microsoft\\s+", "").replaceFirst("\\s+Desktop$", "");
        return extra.isEmpty() ? shortName : shortName + " (" + extra + ")";
    }
}
