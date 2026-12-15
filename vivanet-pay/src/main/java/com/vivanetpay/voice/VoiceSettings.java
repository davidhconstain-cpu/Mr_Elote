package com.vivanetpay.voice;

/**
 * Preferencias de voz (RF-016).
 *
 * @param enabled       voz activada
 * @param volume        0..100
 * @param rate          velocidad -10..10 (0 = normal)
 * @param voiceName     nombre de voz de Windows preferida (p. ej. es-CO), nullable = predeterminada del sistema
 * @param includeSender incluir el remitente en el anuncio
 * @param style         estilo de las frases de pago confirmado (personalidad)
 * @param chime         tocar un sonido de caja antes de anunciar un pago confirmado
 * @param cloudVoice    voz de Azure (p. ej. {@code es-CO-SalomeNeural}); null = solo voces de Windows
 */
public record VoiceSettings(boolean enabled, int volume, int rate, String voiceName, boolean includeSender,
                            VoiceStyle style, boolean chime, String cloudVoice) {
    public VoiceSettings {
        if (volume < 0 || volume > 100) {
            throw new IllegalArgumentException("volume debe estar entre 0 y 100");
        }
        if (rate < -10 || rate > 10) {
            throw new IllegalArgumentException("rate debe estar entre -10 y 10");
        }
        style = style == null ? VoiceStyle.FORMAL : style;
        cloudVoice = cloudVoice == null || cloudVoice.isBlank() ? null : cloudVoice.strip();
    }

    /** Sin personalidad (estilo formal, sin sonido, solo voces de Windows). */
    public VoiceSettings(boolean enabled, int volume, int rate, String voiceName, boolean includeSender) {
        this(enabled, volume, rate, voiceName, includeSender, VoiceStyle.FORMAL, false, null);
    }

    public static VoiceSettings defaults() {
        return new VoiceSettings(true, 80, 0, null, false);
    }

    public VoiceSettings withEnabled(boolean v) {
        return new VoiceSettings(v, volume, rate, voiceName, includeSender, style, chime, cloudVoice);
    }

    public VoiceSettings withPersonality(VoiceStyle s, boolean withChime, String cloud) {
        return new VoiceSettings(enabled, volume, rate, voiceName, includeSender, s, withChime, cloud);
    }
}
