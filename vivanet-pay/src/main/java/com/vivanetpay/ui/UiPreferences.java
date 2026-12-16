package com.vivanetpay.ui;

import com.vivanetpay.persistence.SettingsRepository;

/** Preferencias de la interfaz persistidas en la tabla {@code app_setting}. Accede a la base: fuera del hilo de UI. */
public final class UiPreferences {
    public static final String MINIMIZE_TO_TRAY = "ui.minimizeToTray";
    public static final String START_WITH_WINDOWS = "ui.startWithWindows";
    public static final String THEME = "ui.theme";
    /** La ventana pequeña de esquina estaba abierta: se vuelve a abrir al iniciar. */
    public static final String MINI_WINDOW = "ui.miniWindow";
    public static final String VOICE_ENABLED = "voice.enabled";
    public static final String VOICE_VOLUME = "voice.volume";
    public static final String VOICE_RATE = "voice.rate";
    /** Decir el nombre de quien paga (DP-09, decidido por el propietario el 08/12/2026: sí por defecto). */
    /** Nombre exacto de la voz elegida; vacío = automática (español de Colombia si hay). */
    public static final String VOICE_NAME = "voice.name";
    public static final String VOICE_SENDER = "voice.includeSender";
    /** Estilo de las frases (FORMAL, ALEGRE, PAISA, COSTENO). */
    public static final String VOICE_STYLE = "voice.style";
    /** Sonido de caja antes de los pagos confirmados. */
    public static final String VOICE_CHIME = "voice.chime";
    /** Voz de Azure elegida (p. ej. es-CO-SalomeNeural); vacío = voces de Windows. */
    public static final String VOICE_CLOUD = "voice.cloudVoice";
    /** Región del recurso de Azure Speech (p. ej. eastus). La clave va en el almacén seguro. */
    public static final String VOICE_AZURE_REGION = "voice.azure.region";

    private final SettingsRepository repo;

    public UiPreferences(SettingsRepository repo) {
        this.repo = repo;
    }

    public boolean getBoolean(String key, boolean def) {
        return repo.get(key).map(Boolean::parseBoolean).orElse(def);
    }

    public String getString(String key, String def) {
        return repo.get(key).orElse(def);
    }

    public int getInt(String key, int def) {
        try {
            return repo.get(key).map(Integer::parseInt).orElse(def);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public void put(String key, String value) {
        repo.put(key, value);
    }

    public void put(String key, boolean value) {
        repo.put(key, Boolean.toString(value));
    }

    public void put(String key, int value) {
        repo.put(key, Integer.toString(value));
    }
}
