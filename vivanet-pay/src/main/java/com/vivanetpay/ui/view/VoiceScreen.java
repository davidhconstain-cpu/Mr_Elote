package com.vivanetpay.ui.view;

import com.vivanetpay.ui.Background;
import com.vivanetpay.ui.Ui;
import com.vivanetpay.ui.UiContext;
import com.vivanetpay.ui.UiPreferences;
import com.vivanetpay.voice.AnnouncementMessages;
import com.vivanetpay.voice.AzureSpeechEngine;
import com.vivanetpay.voice.PersonalitySpeechEngine;
import com.vivanetpay.voice.VoiceOption;
import com.vivanetpay.voice.VoiceSettings;
import com.vivanetpay.voice.VoiceStyle;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Voz (RF-015, RF-016): activar, silenciar al instante, volumen, velocidad y prueba. */
public final class VoiceScreen implements Screen {
    private final UiContext ctx;
    private final VBox root = new VBox(12);
    private final CheckBox enabled = new CheckBox("Anunciar pagos por voz");
    private final CheckBox includeSender = new CheckBox("Decir el nombre de quien paga");
    /** Opción "automática": la guarda como voz vacía. */
    private static final VoiceOption AUTO = new VoiceOption("", "", "");
    private final ComboBox<VoiceOption> voice = new ComboBox<>();
    private final Label voiceHint = Ui.muted("");
    private boolean voicesLoaded;
    private final ToggleButton mute = new ToggleButton("Silenciar ahora");
    private final Slider volume = new Slider(0, 100, 80);
    private final Slider rate = new Slider(-10, 10, 0);
    private final Label volumeText = new Label();
    private final Label rateText = new Label();
    private final Label engine = Ui.muted("");
    private boolean loading;
    private final ComboBox<VoiceStyle> style = new ComboBox<>();
    private final Label styleExample = Ui.muted("");
    private final CheckBox chime = new CheckBox("Sonido de caja registradora antes de cada pago confirmado");
    /** "Ninguna" = usar solo voces de Windows. */
    private static final AzureSpeechEngine.CloudVoice NO_CLOUD = new AzureSpeechEngine.CloudVoice("",
            "Ninguna: usar la voz de Windows de arriba");
    private final ComboBox<AzureSpeechEngine.CloudVoice> cloudVoice = new ComboBox<>();
    private final TextField azureRegion = Ui.named(new TextField(), "Región de Azure");
    private final PasswordField azureKey = Ui.named(new PasswordField(), "Clave de Azure");
    private final Label azureStatus = Ui.muted("");

    public VoiceScreen(UiContext ctx) {
        this.ctx = ctx;
        volume.setShowTickLabels(true);
        volume.setMajorTickUnit(25);
        rate.setShowTickLabels(true);
        rate.setMajorTickUnit(5);
        rate.setSnapToTicks(true);
        rate.setMinorTickCount(0);
        Button test = new Button("Probar voz");
        test.setOnAction(e -> ctx.app.voiceService().testVoice());
        enabled.setOnAction(e -> save());
        voice.setPromptText("Cargando voces…");
        voice.setMaxWidth(420);
        voice.setAccessibleText("Voz para los anuncios");
        voice.setConverter(new StringConverter<>() {
            @Override
            public String toString(VoiceOption v) {
                return v == null ? "" : v == AUTO ? "Automática (español, preferiblemente de Colombia)" : v.label();
            }

            @Override
            public VoiceOption fromString(String s) {
                return null;
            }
        });
        voice.setOnAction(e -> save());
        includeSender.setOnAction(e -> save());
        includeSender.setAccessibleHelp("Ejemplo: Pago recibido de Ana Pérez por cincuenta mil pesos desde Nequi");
        mute.setOnAction(e -> {
            ctx.app.voiceService().setMuted(mute.isSelected());
            ctx.shell.onPreferencesChanged();
        });
        // Textos derivados por binding (antes se actualizaban a mano con listeners)
        volumeText.textProperty().bind(Bindings.createStringBinding(
                () -> "Volumen: " + (int) volume.getValue() + " %", volume.valueProperty()));
        rateText.textProperty().bind(Bindings.createStringBinding(
                () -> "Velocidad: " + (int) rate.getValue() + " (0 = normal)", rate.valueProperty()));
        mute.textProperty().bind(Bindings.when(mute.selectedProperty())
                .then("🔇 Voz silenciada: pulsa para activar").otherwise("Silenciar ahora"));
        volume.setAccessibleText("Volumen de la voz, de 0 a 100 por ciento");
        rate.setAccessibleText("Velocidad de la voz, de menos 10 a 10; 0 es normal");
        // Guardado con pausa (debounce): también guarda al mover el control con el teclado, no solo con el ratón.
        PauseTransition debounce = new PauseTransition(Duration.millis(400));
        debounce.setOnFinished(e -> save());
        volume.valueProperty().addListener((o, a, b) -> {
            if (!loading) {
                debounce.playFromStart();
            }
        });
        rate.valueProperty().addListener((o, a, b) -> {
            if (!loading) {
                debounce.playFromStart();
            }
        });
        style.getItems().setAll(VoiceStyle.values());
        style.setConverter(new StringConverter<>() {
            @Override
            public String toString(VoiceStyle s) {
                return s == null ? "" : s.label();
            }

            @Override
            public VoiceStyle fromString(String s) {
                return null;
            }
        });
        style.setAccessibleText("Personalidad de los anuncios");
        style.setOnAction(e -> save());
        chime.setOnAction(e -> save());
        cloudVoice.getItems().add(NO_CLOUD);
        cloudVoice.getItems().addAll(AzureSpeechEngine.VOICES);
        cloudVoice.setConverter(new StringConverter<>() {
            @Override
            public String toString(AzureSpeechEngine.CloudVoice c) {
                return c == null ? "" : c.label();
            }

            @Override
            public AzureSpeechEngine.CloudVoice fromString(String s) {
                return null;
            }
        });
        cloudVoice.setAccessibleText("Voz de Internet (Azure)");
        cloudVoice.setValue(NO_CLOUD);
        cloudVoice.setOnAction(e -> save());
        azureRegion.setPromptText("Región, ej. eastus");
        azureRegion.setPrefColumnCount(12);
        azureKey.setPromptText("Clave del recurso de Voz de Azure");
        azureKey.setPrefColumnCount(28);
        Button saveAzure = new Button("Guardar clave");
        saveAzure.setOnAction(e -> saveAzure());

        root.getChildren().addAll(Ui.title("Voz"), enabled, includeSender,
                Ui.muted("Ejemplo: \"Pago recibido de Ana Pérez por cincuenta mil pesos desde Nequi.\" Desactívalo si no quieres "
                        + "que los clientes escuchen los nombres."),
                new Label("Voz:"), voice, voiceHint,
                Ui.heading("Personalidad"), new HBox(8, new Label("Estilo:"), style), styleExample, chime,
                Ui.muted("Los posibles pagos (por verificar) siempre se anuncian en tono neutro y sin sonido."),
                Ui.heading("Voces de Internet (más naturales)"),
                Ui.muted("Voces de Microsoft Azure que suenan como una persona. Necesitan Internet y una clave gratuita "
                        + "de Azure (500.000 letras gratis al mes, de sobra para un negocio). Si no hay Internet, se usa la "
                        + "voz de Windows."),
                new HBox(8, new Label("Voz de Internet:"), cloudVoice),
                new HBox(8, azureRegion, azureKey, saveAzure), azureStatus,
                mute, volumeText, volume, rateText, rate, test, engine,
                Ui.muted("No se reproducen movimientos históricos. Si la voz está silenciada o falla, verás un aviso visual."));
        root.setPadding(new Insets(18));
    }

    @Override
    public String id() {
        return "voice";
    }

    @Override
    public String title() {
        return "Voz";
    }

    @Override
    public Node node() {
        return root;
    }

    @Override
    public void refresh() {
        VoiceSettings s = ctx.app.voiceService().settings();
        loading = true;
        enabled.setSelected(s.enabled());
        includeSender.setSelected(s.includeSender());
        volume.setValue(s.volume());
        rate.setValue(s.rate());
        mute.setSelected(ctx.app.voiceService().isMuted());
        selectVoice(s.voiceName());
        style.setValue(s.style());
        chime.setSelected(s.chime());
        cloudVoice.setValue(cloudVoice.getItems().stream().filter(c -> c.id().equals(s.cloudVoice() == null ? ""
                : s.cloudVoice())).findFirst().orElse(NO_CLOUD));
        styleExample.setText("Ejemplo: \"" + AnnouncementMessages.sample(s).replaceFirst("^Prueba de voz\\. ", "") + "\"");
        loading = false;
        Background.run(() -> ctx.prefs.getString(UiPreferences.VOICE_AZURE_REGION, ""), r -> azureRegion.setText(r),
                e -> { });
        showAzureStatus();
        if (!voicesLoaded) {
            loadVoices();
        }
        engine.setText("Motor de voz: " + ctx.app.speechEngine().id()
                + (ctx.app.speechEngine().isAvailable() ? " (disponible)" : " (NO disponible: revisa el audio de Windows)"));
    }

    private void save() {
        if (loading) {
            return;
        }
        VoiceSettings old = ctx.app.voiceService().settings();
        AzureSpeechEngine.CloudVoice cv = cloudVoice.getValue();
        VoiceSettings next = new VoiceSettings(enabled.isSelected(), (int) Math.round(volume.getValue()),
                (int) Math.round(rate.getValue()), selectedVoiceName(old), includeSender.isSelected(),
                style.getValue() == null ? old.style() : style.getValue(), chime.isSelected(),
                cv == null || cv == NO_CLOUD ? null : cv.id());
        styleExample.setText("Ejemplo: \"" + AnnouncementMessages.sample(next).replaceFirst("^Prueba de voz\\. ", "") + "\"");
        showAzureStatus();
        ctx.app.voiceService().updateSettings(next);
        Background.run(() -> {
            ctx.prefs.put(UiPreferences.VOICE_ENABLED, next.enabled());
            ctx.prefs.put(UiPreferences.VOICE_VOLUME, next.volume());
            ctx.prefs.put(UiPreferences.VOICE_RATE, next.rate());
            ctx.prefs.put(UiPreferences.VOICE_SENDER, next.includeSender());
            ctx.prefs.put(UiPreferences.VOICE_NAME, next.voiceName() == null ? "" : next.voiceName());
            ctx.prefs.put(UiPreferences.VOICE_STYLE, next.style().name());
            ctx.prefs.put(UiPreferences.VOICE_CHIME, next.chime());
            ctx.prefs.put(UiPreferences.VOICE_CLOUD, next.cloudVoice() == null ? "" : next.cloudVoice());
        }, () -> { }, e -> ctx.shell.banner("No se pudieron guardar las preferencias de voz: " + Ui.describe(e)));
    }

    private PersonalitySpeechEngine personality() {
        return ctx.app.speechEngine() instanceof PersonalitySpeechEngine p ? p : null;
    }

    private void showAzureStatus() {
        PersonalitySpeechEngine p = personality();
        VoiceSettings s = ctx.app.voiceService().settings();
        if (p == null) {
            azureStatus.setText("");
        } else if (s.cloudVoice() == null) {
            azureStatus.setText(p.azure().isConfigured() ? "Clave de Azure guardada. Elige una voz de Internet para usarla."
                    : "Sin voz de Internet.");
        } else if (!p.azure().isConfigured()) {
            azureStatus.setText("⚠ Falta guardar la región y la clave de Azure; mientras tanto se usa la voz de Windows.");
        } else if (p.lastCloudError() != null) {
            azureStatus.setText("⚠ La última vez Azure falló (" + p.lastCloudError() + "); se usó la voz de Windows.");
        } else {
            azureStatus.setText("✔ Voz de Internet lista. Pulsa «Probar voz».");
        }
    }

    private void saveAzure() {
        PersonalitySpeechEngine p = personality();
        if (p == null) {
            return;
        }
        String region = azureRegion.getText() == null ? "" : azureRegion.getText().strip().toLowerCase(java.util.Locale.ROOT);
        char[] secret = azureKey.getText() == null ? new char[0] : azureKey.getText().strip().toCharArray();
        if (secret.length > 0 && !AzureSpeechEngine.isValidRegion(region)) {
            azureStatus.setText("✖ Escribe la región tal como aparece en Azure, por ejemplo eastus o brazilsouth.");
            return;
        }
        azureKey.clear();
        Background.run(() -> {
            ctx.prefs.put(UiPreferences.VOICE_AZURE_REGION, region);
            if (secret.length == 0) {
                ctx.app.secretStore().delete(AzureSpeechEngine.SECRET_KEY);
            } else {
                ctx.app.secretStore().put(AzureSpeechEngine.SECRET_KEY, secret);
            }
            p.azure().configure(region, secret.length == 0 ? null : secret);
            java.util.Arrays.fill(secret, '\0');
            return p.azure().isConfigured();
        }, ok -> {
            showAzureStatus();
            if (!ok) {
                azureStatus.setText("Clave de Azure borrada: se usa la voz de Windows.");
            }
        }, e -> azureStatus.setText("✖ No se pudo guardar la clave: " + Ui.describe(e)));
    }

    private String selectedVoiceName(VoiceSettings old) {
        VoiceOption v = voice.getValue();
        if (!voicesLoaded || v == null) {
            return old.voiceName(); // la lista aún no cargó: conservar la elección guardada
        }
        return v == AUTO ? null : v.name();
    }

    private void selectVoice(String name) {
        VoiceOption pick = AUTO;
        for (VoiceOption v : voice.getItems()) {
            if (v != AUTO && v.name().equals(name)) {
                pick = v;
            }
        }
        if (!voice.getItems().isEmpty()) {
            voice.setValue(pick);
        }
    }

    private void loadVoices() {
        Background.run(() -> ctx.app.speechEngine().voices(), list -> {
            List<VoiceOption> items = new ArrayList<>();
            items.add(AUTO);
            items.addAll(list.stream()
                    .sorted(Comparator.comparing((VoiceOption v) -> !v.spanish()).thenComparing(VoiceOption::label))
                    .toList());
            loading = true;
            voice.getItems().setAll(items);
            voicesLoaded = true;
            selectVoice(ctx.app.voiceService().settings().voiceName());
            loading = false;
            long spanish = list.stream().filter(VoiceOption::spanish).count();
            voiceHint.setText(list.isEmpty()
                    ? "No se encontraron voces para elegir; se usa la voz predeterminada de Windows."
                    : spanish + " voz(es) en español de " + list.size() + " instaladas. Para agregar más: Configuración "
                    + "de Windows → Hora e idioma → Idioma y región → Español → Opciones → Voz. Elige una y pulsa "
                    + "\"Probar voz\".");
        }, e -> {
            voicesLoaded = false;
            voice.setPromptText("No se pudieron leer las voces");
            voiceHint.setText("No se pudo leer la lista de voces de Windows: " + Ui.describe(e));
        });
    }
}
