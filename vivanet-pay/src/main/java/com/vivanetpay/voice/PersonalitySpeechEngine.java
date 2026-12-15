package com.vivanetpay.voice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Motor que agrega personalidad al de Windows: sonido de caja antes del anuncio y, si se eligió, voz de Azure.
 * Si Azure no responde, se usa la voz de Windows para no perder el anuncio. Si el sonido falla, se sigue con la voz.
 */
public final class PersonalitySpeechEngine implements SpeechEngine {
    private static final Logger log = LoggerFactory.getLogger(PersonalitySpeechEngine.class);

    /** Punto de prueba: reproduce el sonido de caja. */
    interface ChimePlayer {
        void play(int volume) throws SpeechException;
    }

    /** Punto de prueba: dice el texto con Azure. */
    interface CloudSpeaker {
        boolean isConfigured();

        void speak(String text, VoiceSettings s) throws SpeechException;
    }

    private final SpeechEngine local;
    private final AzureSpeechEngine azure;
    private final CloudSpeaker cloud;
    private final ChimePlayer chime;
    private volatile String lastCloudError;

    public PersonalitySpeechEngine(SpeechEngine local, AzureSpeechEngine azure) {
        this(local, azure, new CloudSpeaker() {
            @Override
            public boolean isConfigured() {
                return azure.isConfigured();
            }

            @Override
            public void speak(String text, VoiceSettings s) throws SpeechException {
                azure.speak(text, s);
            }
        }, v -> AudioPlayer.playPcm(Chime.pcm(), Chime.RATE, v));
    }

    PersonalitySpeechEngine(SpeechEngine local, AzureSpeechEngine azure, CloudSpeaker cloud, ChimePlayer chime) {
        this.local = local;
        this.azure = azure;
        this.cloud = cloud;
        this.chime = chime;
    }

    public AzureSpeechEngine azure() {
        return azure;
    }

    /** Último error de Azure (para mostrarlo en la pantalla Voz); null si el último anuncio salió bien. */
    public String lastCloudError() {
        return lastCloudError;
    }

    @Override
    public String id() {
        return local.id() + (cloud.isConfigured() ? " + azure" : "");
    }

    @Override
    public boolean isAvailable() {
        return local.isAvailable() || cloud.isConfigured();
    }

    @Override
    public void speak(String text, VoiceSettings s) throws SpeechException {
        if (text == null || text.isBlank()) {
            return;
        }
        if (s.chime()) {
            try {
                chime.play(s.volume());
            } catch (SpeechException | RuntimeException e) {
                log.warn("No se pudo tocar el sonido de caja: {}", e.getMessage());
            }
        }
        if (s.cloudVoice() != null && cloud.isConfigured()) {
            try {
                cloud.speak(text, s);
                lastCloudError = null;
                return;
            } catch (SpeechException | RuntimeException e) {
                lastCloudError = e.getMessage();
                log.warn("Voz de Azure falló, se usa la de Windows: {}", e.getMessage());
            }
        }
        local.speak(text, s);
    }

    @Override
    public List<VoiceOption> voices() throws SpeechException {
        return local.voices();
    }
}
