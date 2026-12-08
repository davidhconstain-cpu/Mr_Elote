package com.vivanetpay.voice;

/**
 * Motor de síntesis de voz. Las llamadas a {@link #speak} son BLOQUEANTES hasta terminar la reproducción;
 * la {@link AnnouncementQueue} las invoca desde un único hilo, nunca desde el hilo de UI.
 */
public interface SpeechEngine {

    /** Identificador del motor (para diagnóstico). */
    String id();

    /** @return true si hay motor/dispositivo de audio disponible. */
    boolean isAvailable();

    /**
     * Reproduce el texto en español.
     *
     * @throws SpeechException si el audio falla (la cola registra FALLIDO y la UI muestra aviso visual)
     */
    void speak(String text, VoiceSettings settings) throws SpeechException;

    /**
     * Voces instaladas que el usuario puede elegir. Puede tardar (llamar fuera del hilo de UI).
     *
     * @return lista posiblemente vacía (motor sin voces seleccionables)
     */
    default java.util.List<VoiceOption> voices() throws SpeechException {
        return java.util.List.of();
    }

    /** Excepción de reproducción. */
    final class SpeechException extends Exception {
        public SpeechException(String message) {
            super(message);
        }

        public SpeechException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
