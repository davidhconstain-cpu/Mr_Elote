package com.vivanetpay.ui;

import com.vivanetpay.app.AppConfig;
import com.vivanetpay.licensing.LicenseInfo;
import com.vivanetpay.app.Bootstrap;
import com.vivanetpay.app.AppContext;
import com.vivanetpay.application.AppEvent;
import com.vivanetpay.application.AppEventBus;
import com.vivanetpay.domain.ConnectorStatus;
import com.vivanetpay.parsing.DefaultParsers;
import com.vivanetpay.security.SecretStores;
import com.vivanetpay.voice.SpeechEngines;
import com.vivanetpay.voice.VoiceSettings;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.AccessibleRole;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Aplicación JavaFX de Vivanet Pay. Inicia el núcleo ({@link Bootstrap}) en un hilo de fondo, mantiene la app viva
 * en la bandeja ({@code Platform.setImplicitExit(false)}) y refleja los eventos del {@link AppEventBus} con
 * {@code Platform.runLater}. Argumento {@code --minimized}: inicia sin mostrar la ventana (inicio con Windows).
 */
public class MainApp extends Application implements UiContext.Shell {
    private static final class Log {
        static final Logger L = LoggerFactory.getLogger(MainApp.class);
    }

    private Stage stage;
    private UiContext ctx;
    private MainWindow window;
    private TrayController tray;
    private boolean trayInstalled;
    private MiniWindow mini;
    private boolean miniLoading;
    private boolean minimizeToTray = true;
    private boolean trayHintShown;
    private final List<AppEventBus.Subscription> subscriptions = new ArrayList<>();
    /** Revisa cada 30 s si cambió la IP del computador en la Wi‑Fi (aviso para actualizar MacroDroid). */
    private java.util.concurrent.ScheduledExecutorService ipWatch;
    static final String BANNER_IP = "red:ip";
    static final String BANNER_LICENSE = "licencia";
    static final String BANNER_SUMMARY = "resumen";
    /** true mientras la licencia no permite capturar (se pausaron los conectores por eso). */
    private volatile boolean licenseBlocked;
    /** Día (yyyy-MM-dd) del último recordatorio de vencimiento en la bandeja: uno por día. */
    private String lastLicenseReminderDay;
    private final AtomicBoolean refreshQueued = new AtomicBoolean();
    private final AtomicBoolean exiting = new AtomicBoolean();

    @Override
    public void start(Stage primary) {
        System.setProperty("java.awt.headless", "false");
        AppConfig config = AppConfig.load();
        if (System.getProperty(AppConfig.LOG_DIR_PROPERTY) == null) {
            System.setProperty(AppConfig.LOG_DIR_PROPERTY, config.logsDir().toString());
        }
        Platform.setImplicitExit(false);
        this.stage = primary;
        boolean minimized = getParameters().getRaw().contains(WindowsStartup.MINIMIZED_ARG);
        primary.setTitle("Vivanet Pay");
        primary.setMinWidth(900);
        primary.setMinHeight(620);
        Label loading = new Label("Iniciando Vivanet Pay…");
        loading.getStyleClass().add("loading");
        loading.setWrapText(true);
        loading.setAccessibleRole(AccessibleRole.TEXT);
        Theme.followSystem();
        OAuthLinkDialog.install();
        Scene scene = new Scene(new StackPane(loading), 1100, 720);
        Theme.apply(scene);
        primary.setScene(scene);
        primary.setOnCloseRequest(e -> {
            e.consume();
            onCloseRequested();
        });
        if (!minimized) {
            primary.show();
        }
        Thread.ofPlatform().name("vivanet-bootstrap").daemon().start(() -> {
            try {
                Bootstrap.Result result = Bootstrap.start(AppContext.builder(config)
                        .speechEngine(SpeechEngines.create())
                        .secretStore(SecretStores.forCurrentOs(config.dataDir()))
                        .parsers(DefaultParsers.all()));
                Platform.runLater(() -> onReady(result, scene, minimized));
            } catch (Throwable t) {
                Log.L.error("No se pudo iniciar Vivanet Pay", t);
                Platform.runLater(() -> loading.setText("No se pudo iniciar Vivanet Pay:\n" + Ui.describe(t)
                        + "\n\nRevisa los logs en " + config.logsDir()));
                Platform.runLater(() -> stage.show());
            }
        });
    }

    private void onReady(Bootstrap.Result result, Scene scene, boolean minimized) {
        ctx = new UiContext(result);
        ctx.shell = this;
        window = new MainWindow(ctx);
        scene.setRoot(window.root());
        subscribeBus();
        tray = new TrayController(new TrayController.Actions() {
            @Override
            public void open() {
                Platform.runLater(MainApp.this::showWindow);
            }

            @Override
            public void toggleCapture() {
                Platform.runLater(MainApp.this::toggleCapture);
            }

            @Override
            public void toggleMute() {
                Platform.runLater(MainApp.this::toggleMute);
            }

            @Override
            public void toggleMiniWindow() {
                Platform.runLater(MainApp.this::toggleMiniWindow);
            }

            @Override
            public void exit() {
                Platform.runLater(() -> {
                    showWindow();
                    requestExit();
                });
            }
        });
        trayInstalled = tray.install();
        startIpWatch();
        if (minimized && !trayInstalled) {
            stage.show(); // sin bandeja no se puede ocultar del todo
        }
        Background.run(() -> {
            minimizeToTray = ctx.prefs.getBoolean(UiPreferences.MINIMIZE_TO_TRAY, true);
            applySavedVoiceSettings();
            return ctx.prefs.getBoolean(UiPreferences.MINI_WINDOW, false);
        }, miniOpen -> {
            updateTray();
            if (miniOpen) {
                setMiniWindow(true, false);
            }
        }, e -> Log.L.warn("No se pudieron leer las preferencias: {}", e.getMessage()));
        Background.run(() -> ctx.app.dailySummaryScheduler().config().businessName(), window::setBusinessName,
                e -> Log.L.warn("No se pudo leer el nombre del negocio: {}", e.getMessage()));
        Background.run(() -> Theme.Mode.parse(ctx.prefs.getString(UiPreferences.THEME, null)), Theme::setMode,
                e -> Log.L.warn("No se pudo leer el tema guardado: {}", e.getMessage()));
        updateTray();
        if (!result.databaseHealthy()) {
            banner("La base de datos tiene problemas de integridad. Ve a Diagnóstico y restaura un respaldo.");
        }
        licenseBlocked = ctx.app.config().licenseEnforce() && !result.license().status().allowsCapture();
        if (result.databaseHealthy()) {
            showLicenseNotice(result.license());
        }
        ipWatch.scheduleWithFixedDelay(this::checkLicense, 1, 1, java.util.concurrent.TimeUnit.HOURS);
        ipWatch.scheduleWithFixedDelay(this::tickDailySummary, 2, 1, java.util.concurrent.TimeUnit.MINUTES);
        ipWatch.scheduleWithFixedDelay(this::tickCashAutoClose, 1, 1, java.util.concurrent.TimeUnit.MINUTES);
        // la ventana pequeña también se refresca sola (cambio de día, pagos revisados desde otra pantalla)
        ipWatch.scheduleWithFixedDelay(() -> Platform.runLater(this::refreshMiniWindow), 30, 30,
                java.util.concurrent.TimeUnit.SECONDS);
        Log.L.info("Interfaz lista (bandeja: {}, minimizado: {})", trayInstalled, minimized);
    }

    private void applySavedVoiceSettings() {
        VoiceSettings cur = ctx.app.voiceService().settings();
        ctx.app.voiceService().updateSettings(new VoiceSettings(
                ctx.prefs.getBoolean(UiPreferences.VOICE_ENABLED, cur.enabled()),
                clamp(ctx.prefs.getInt(UiPreferences.VOICE_VOLUME, cur.volume()), 0, 100),
                clamp(ctx.prefs.getInt(UiPreferences.VOICE_RATE, cur.rate()), -10, 10),
                blankToNull(ctx.prefs.getString(UiPreferences.VOICE_NAME, cur.voiceName())),
                ctx.prefs.getBoolean(UiPreferences.VOICE_SENDER, true),
                com.vivanetpay.voice.VoiceStyle.parse(ctx.prefs.getString(UiPreferences.VOICE_STYLE, "FORMAL")),
                ctx.prefs.getBoolean(UiPreferences.VOICE_CHIME, false),
                blankToNull(ctx.prefs.getString(UiPreferences.VOICE_CLOUD, ""))));
        if (ctx.app.speechEngine() instanceof com.vivanetpay.voice.PersonalitySpeechEngine p) {
            char[] secret = ctx.app.secretStore().get(com.vivanetpay.voice.AzureSpeechEngine.SECRET_KEY).orElse(null);
            try {
                p.azure().configure(ctx.prefs.getString(UiPreferences.VOICE_AZURE_REGION, ""), secret);
            } finally {
                if (secret != null) {
                    java.util.Arrays.fill(secret, '\0');
                }
            }
        }
    }

    private void startIpWatch() {
        com.vivanetpay.app.LanIpWatcher watcher = new com.vivanetpay.app.LanIpWatcher(
                () -> com.vivanetpay.app.LanReceiverSetup.configuredLanIp(
                        ctx.app.config().connectorSettings(com.vivanetpay.domain.ConnectorType.ANDROID_WEBHOOK)),
                com.vivanetpay.integration.android.LanAddresses::detect,
                ev -> Platform.runLater(() -> onIpEvent(ev)));
        ipWatch = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "vivanet-ip-watch");
            t.setDaemon(true);
            return t;
        });
        if (ctx.app.config().enabledConnectors().contains(com.vivanetpay.domain.ConnectorType.ANDROID_WEBHOOK)) {
            // vigilar la IP solo con el receptor del celular activo; el ejecutor sirve también a licencia, resumen y caja
            ipWatch.scheduleWithFixedDelay(watcher::check, 5, 30, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    /** Siempre en el hilo de JavaFX. */
    private void onIpEvent(com.vivanetpay.app.LanIpWatcher.Event ev) {
        if (exiting.get()) {
            return;
        }
        switch (ev) {
            case com.vivanetpay.app.LanIpWatcher.Event.Changed c -> {
                int port = ctx.app.config().getInt("connector.android.port",
                        com.vivanetpay.integration.android.AndroidWebhookConfig.DEFAULT_PORT);
                boolean tls = ctx.app.connectorRegistry().all().stream().anyMatch(x ->
                        x instanceof com.vivanetpay.integration.android.AndroidWebhookConnector a && a.tlsEnabled());
                String url = com.vivanetpay.app.LanReceiverSetup.webhookUrl(c.newIp(), port, tls);
                Log.L.warn("La IP del computador cambió de {} a {}", c.oldIp(), c.newIp());
                notifyUser(BANNER_IP, "Cambió la IP del computador",
                        "era " + c.oldIp() + " y ahora es " + c.newIp() + ". El celular no puede enviar avisos hasta "
                                + "que la actualices: Conectores → Android → «Usar esta red», y en MacroDroid cambia la "
                                + "URL a " + url + " (los pagos siguen entrando por Gmail).", true);
            }
            case com.vivanetpay.app.LanIpWatcher.Event.NoNetwork n -> notifyUser(BANNER_IP,
                    "El computador no está en la Wi‑Fi",
                    "el celular no puede enviar avisos (antes en " + n.oldIp() + "). Reconecta la Wi‑Fi; los pagos "
                            + "siguen entrando por Gmail.", true);
            case com.vivanetpay.app.LanIpWatcher.Event.Restored r -> {
                if (window != null) {
                    window.clearBanner(BANNER_IP);
                }
                if (trayInstalled) {
                    tray.notify("Recepción del celular restablecida", "Escuchando en " + r.ip() + ".", false);
                }
            }
        }
        scheduleRefresh();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void subscribeBus() {
        AppEventBus bus = ctx.app.eventBus();
        subscriptions.add(bus.subscribeAll(e -> Platform.runLater(() -> onEvent(e))));
    }

    /** Siempre en el hilo de JavaFX. */
    private void onEvent(AppEvent e) {
        if (exiting.get()) {
            return;
        }
        scheduleRefresh();
        updateTray();
        switch (e) {
            case AppEvent.AnnouncementNotPlayed n -> {
                String msg = n.message() == null ? "Evento sin anunciar" : n.message();
                boolean silenced = ctx.app.voiceService().isMuted();
                notifyUser(silenced ? "Voz silenciada" : "Falló el aviso de voz",
                        msg + (n.reason() == null ? "" : " (" + n.reason() + ")"), true);
            }
            case AppEvent.ConnectorStatusChanged c when c.current().status().needsAttention()
                    && c.current().status() != ConnectorStatus.PAUSADO ->
                notifyUser("conector:" + c.current().type(),
                        Formats.connectorType(c.current().type()) + ": " + c.current().status().label(),
                        Formats.recommendedAction(c.current().type(), c.current().status()), true);
            case AppEvent.ConnectorStatusChanged c when c.current().status() == ConnectorStatus.CONECTADO -> {
                // Se recuperó: quitar el aviso de ese conector si sigue en pantalla.
                if (window != null) {
                    window.clearBanner("conector:" + c.current().type());
                }
            }
            case AppEvent.EventNeedsReview r ->
                notifyUser("Pago por verificar", "Hay un evento pendiente de revisión.", false);
            default -> { }
        }
    }

    private void scheduleRefresh() {
        if (refreshQueued.compareAndSet(false, true)) {
            Platform.runLater(() -> {
                refreshQueued.set(false);
                if (window != null) {
                    window.refreshCurrent();
                }
                refreshMiniWindow();
            });
        }
    }

    // ---- Ventana pequeña de esquina ----

    @Override
    public void toggleMiniWindow() {
        setMiniWindow(mini == null || !mini.isShowing(), true);
    }

    /** Siempre en el hilo de JavaFX. */
    private void setMiniWindow(boolean show, boolean remember) {
        if (exiting.get() || ctx == null) {
            return;
        }
        if (show) {
            if (mini == null) {
                mini = new MiniWindow(this::showWindow, () -> rememberMiniWindow(false));
            }
            mini.show();
            updateTray();
            refreshMiniWindow();
        } else if (mini != null) {
            mini.hide();
        }
        if (remember) {
            rememberMiniWindow(show);
        }
    }

    private void rememberMiniWindow(boolean open) {
        Background.execute(() -> {
            try {
                ctx.prefs.put(UiPreferences.MINI_WINDOW, open);
            } catch (RuntimeException e) {
                Log.L.warn("No se pudo guardar la preferencia de la ventana pequeña: {}", e.getMessage());
            }
        });
    }

    /** Siempre en el hilo de JavaFX; lee el resumen del día fuera de él. */
    private void refreshMiniWindow() {
        if (mini == null || !mini.isShowing() || exiting.get() || miniLoading) {
            return;
        }
        miniLoading = true;
        Background.run(() -> ctx.app.dashboardService().today(), s -> {
            miniLoading = false;
            if (mini != null) {
                mini.update(s);
            }
        }, e -> {
            miniLoading = false;
            Log.L.warn("No se pudo actualizar la ventana pequeña: {}", e.getMessage());
        });
    }

    private void notifyUser(String title, String message, boolean error) {
        notifyUser(null, title, message, error);
    }

    private void notifyUser(String key, String title, String message, boolean error) {
        if (trayInstalled) {
            tray.notify(title, message, error);
        }
        if ((!trayInstalled || stage.isShowing()) && window != null) {
            window.banner(key, title + ": " + message);
        }
    }

    private void updateTray() {
        if (tray == null || ctx == null) {
            return;
        }
        boolean paused = ctx.capturePaused();
        boolean muted = ctx.app.voiceService().isMuted();
        List<String> lines = ctx.connectorStates().stream()
                .map(s -> s.type() + ": " + Formats.connectorStatus(s.status())).toList();
        tray.update(paused, muted, lines);
        ConnectionStatus st = ConnectionStatus.of(ctx.connectorStates(),
                ctx.app.config().getInt("connector.gmail.pollSeconds", 20));
        if (window != null) {
            window.setStatus(st);
        }
        if (mini != null) {
            mini.setStatus(st);
        }
    }

    private void showWindow() {
        stage.show();
        stage.setIconified(false);
        stage.toFront();
        stage.requestFocus();
    }

    private void toggleCapture() {
        boolean pause = !ctx.capturePaused();
        if (!pause && licenseBlocked) {
            showWindow();
            navigate("license");
            banner(BANNER_LICENSE, "No se puede reanudar la captura sin licencia vigente. Activa tu código aquí.");
            return;
        }
        Background.run(() -> ctx.setCapturePaused(pause), () -> {
            updateTray();
            scheduleRefresh();
        }, e -> banner("No se pudo cambiar la captura: " + Ui.describe(e)));
    }

    private void toggleMute() {
        ctx.app.voiceService().setMuted(!ctx.app.voiceService().isMuted());
        updateTray();
        scheduleRefresh();
    }

    private void onCloseRequested() {
        if (ctx == null) {
            doExit();
            return;
        }
        if (trayInstalled && minimizeToTray) {
            stage.hide();
            if (!trayHintShown) {
                trayHintShown = true;
                tray.notify("Vivanet Pay sigue funcionando", "Sigue detectando pagos desde la bandeja del sistema. "
                        + "Usa el icono para abrir o salir.", false);
            }
        } else {
            requestExit();
        }
    }

    // ---- Resumen diario ----

    /** Día (yyyy-MM-dd) del último aviso de que el resumen no se pudo enviar: uno por día. */
    private String lastSummaryWarningDay;

    /** En el hilo del vigilante, cada minuto: cierra el turno de caja que quedó abierto pasada la hora límite. */
    private void tickCashAutoClose() {
        java.util.Optional<com.vivanetpay.cash.CashShift> closed;
        try {
            closed = ctx.app.cashAutoClose().tick();
        } catch (RuntimeException e) {
            // una excepción cancelaría la tarea programada: se registra y se reintenta en un minuto
            Log.L.warn("Cierre automático de caja fallido: {}", e.getClass().getSimpleName());
            return;
        }
        closed.ifPresent(s -> Platform.runLater(() -> {
            if (exiting.get()) {
                return;
            }
            if (trayInstalled) {
                tray.notify("Turno de caja cerrado", "Se cerró automáticamente el turno de " + s.cashier()
                        + ". Revísalo en Caja → Últimos cierres.", false);
            }
            if (window != null) {
                window.refreshCurrent();
            }
        }));
    }

    /** En el hilo del vigilante, cada minuto. */
    private void tickDailySummary() {
        var outcome = ctx.app.dailySummaryScheduler().tick();
        Platform.runLater(() -> {
            if (exiting.get()) {
                return;
            }
            String today = java.time.LocalDate.now(com.vivanetpay.domain.AppTime.BOGOTA).toString();
            switch (outcome) {
                case com.vivanetpay.summary.DailySummaryScheduler.Outcome.Sent s -> {
                    if (trayInstalled) {
                        tray.notify("Resumen diario enviado", "Se envió el resumen a " + String.join(", ", s.to())
                                + ".", false);
                    }
                    if (window != null) {
                        window.clearBanner(BANNER_SUMMARY);
                    }
                }
                case com.vivanetpay.summary.DailySummaryScheduler.Outcome.NotAuthorized n -> {
                    if (!today.equals(lastSummaryWarningDay)) {
                        lastSummaryWarningDay = today;
                        notifyUser(BANNER_SUMMARY, "Resumen diario sin enviar", "falta autorizar el envío con "
                                + "Gmail en la pantalla Caja.", true);
                    }
                }
                case com.vivanetpay.summary.DailySummaryScheduler.Outcome.Failed f -> {
                    if (!today.equals(lastSummaryWarningDay)) {
                        lastSummaryWarningDay = today;
                        notifyUser(BANNER_SUMMARY, "Resumen diario sin enviar", f.message(), true);
                    }
                }
                case com.vivanetpay.summary.DailySummaryScheduler.Outcome.Nothing n -> { }
            }
        });
    }

    // ---- Licencia (DP-07) ----

    /** En el hilo del vigilante: verifica la licencia cada hora (la app suele quedar abierta días enteros). */
    private void checkLicense() {
        try {
            LicenseInfo info = ctx.app.licenseService().check();
            Platform.runLater(() -> applyLicense(info));
        } catch (RuntimeException e) {
            Log.L.warn("No se pudo verificar la licencia: {}", e.getMessage());
        }
    }

    /** Siempre en el hilo de JavaFX. */
    private void applyLicense(LicenseInfo info) {
        if (exiting.get()) {
            return;
        }
        boolean blocked = ctx.app.config().licenseEnforce() && !info.status().allowsCapture();
        if (blocked && !licenseBlocked) {
            licenseBlocked = true;
            Log.L.warn("Captura detenida por licencia: {}", info.status());
            Background.run(() -> ctx.setCapturePaused(true), () -> {
                updateTray();
                scheduleRefresh();
            }, e -> Log.L.warn("No se pudo pausar la captura: {}", e.getMessage()));
            notifyUser(BANNER_LICENSE, info.status().label(), info.message(), true);
            return;
        }
        if (!blocked && licenseBlocked) {
            licenseBlocked = false;
            Background.run(() -> {
                ctx.setCapturePaused(false);
                return com.vivanetpay.app.Bootstrap.startConnectors(ctx.app);
            }, started -> {
                Log.L.info("Captura habilitada por licencia; conectores arrancados: {}", started);
                updateTray();
                scheduleRefresh();
            }, e -> banner("No se pudo iniciar la captura: " + Ui.describe(e)));
        }
        showLicenseNotice(info);
    }

    private void showLicenseNotice(LicenseInfo info) {
        if (window == null) {
            return;
        }
        if (licenseBlocked) {
            window.banner(BANNER_LICENSE, info.message() + " (pantalla Licencia)");
        } else if (info.expiringSoon()) {
            String text = (info.licenseExpiresAt() == null ? "Tu prueba gratuita" : "Tu licencia")
                    + (info.daysRemaining() == 0 ? " está en días de gracia. " : " termina en " + info.daysRemaining()
                    + " día(s). ") + "Renueva en la pantalla Licencia.";
            window.banner(BANNER_LICENSE, text);
            String today = java.time.LocalDate.now(com.vivanetpay.domain.AppTime.BOGOTA).toString();
            if (trayInstalled && !today.equals(lastLicenseReminderDay)) {
                lastLicenseReminderDay = today;
                tray.notify("Vivanet Pay: renueva tu licencia", text, false);
            }
        } else {
            window.clearBanner(BANNER_LICENSE);
        }
    }

    @Override
    public void onLicenseChanged(LicenseInfo info) {
        applyLicense(info);
    }

    private void banner(String key, String message) {
        if (window != null) {
            window.banner(key, message);
        }
    }

    // ---- UiContext.Shell ----

    @Override
    public void navigate(String screenId) {
        window.show(screenId);
    }

    @Override
    public void banner(String message) {
        if (window != null) {
            window.banner(message);
        }
    }

    @Override
    public void onPreferencesChanged() {
        Background.run(() -> {
            minimizeToTray = ctx.prefs.getBoolean(UiPreferences.MINIMIZE_TO_TRAY, true);
            return Boolean.TRUE;
        }, ok -> updateTray(), e -> { });
    }

    @Override
    public void requestExit() {
        if (Ui.confirm("Salir de Vivanet Pay", "Si sales, Vivanet Pay dejará de detectar y anunciar pagos.\n"
                + "¿Seguro que quieres salir?")) {
            doExit();
        }
    }

    private void doExit() {
        if (!exiting.compareAndSet(false, true)) {
            return;
        }
        subscriptions.forEach(AppEventBus.Subscription::close);
        if (ipWatch != null) {
            ipWatch.shutdownNow();
        }
        if (tray != null) {
            tray.remove();
        }
        if (mini != null) {
            mini.hide();
        }
        Thread closer = new Thread(() -> {
            try {
                if (ctx != null) {
                    ctx.app.close();
                }
            } catch (RuntimeException e) {
                Log.L.warn("Error al cerrar: {}", e.getMessage());
            } finally {
                Platform.exit();
                System.exit(0);
            }
        }, "vivanet-shutdown");
        closer.start();
    }

    @Override
    public void stop() {
        // Platform.exit() ya fue llamado por doExit; aquí no se cierra el contexto otra vez.
    }
}
