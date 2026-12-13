package com.vivanetpay.ui.view;

import com.vivanetpay.domain.ConnectorType;
import com.vivanetpay.integration.AuthorizableConnector;
import com.vivanetpay.integration.gmail.GmailCredentials;
import com.vivanetpay.integration.gmail.GmailSettings;
import com.vivanetpay.integration.Connector;
import com.vivanetpay.app.LanReceiverSetup;
import com.vivanetpay.integration.android.AndroidWebhookConnector;
import com.vivanetpay.integration.android.LanAddresses;
import com.vivanetpay.security.SecretBytes;
import com.vivanetpay.ui.Background;
import com.vivanetpay.ui.Formats;
import com.vivanetpay.ui.Ui;
import com.vivanetpay.ui.UiContext;
import com.vivanetpay.ui.viewmodel.ConnectorsViewModel;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Conectores (RF-004, RF-017, RF-025): estado, acción recomendada, pausar/reanudar, autorizar, probar. */
public final class ConnectorsScreen implements Screen {
    private final UiContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox list = new VBox(12);

    public ConnectorsScreen(UiContext ctx) {
        this.ctx = ctx;
        VBox content = new VBox(12, Ui.title("Conectores"), list);
        content.setPadding(new Insets(18));
        root.setContent(content);
        root.setFitToWidth(true);
    }

    @Override
    public String id() {
        return "connectors";
    }

    @Override
    public String title() {
        return "Conectores";
    }

    @Override
    public Node node() {
        return root;
    }

    /** Instantánea calculada fuera del hilo de UI (isAuthorized puede tocar el almacén de secretos). */
    private record Snapshot(Connector connector, ConnectorsViewModel vm, String account,
                            ConnectorsViewModel.AndroidInfo android, List<LanAddresses.Candidate> lan,
                            String configuredLanIp, Path gmailFile, boolean gmailCreds) {
    }

    /** Ruta del archivo de credenciales de Google en este equipo (la configurada o la predeterminada). */
    private Path gmailCredentialsFile() {
        return GmailSettings.from(ctx.app.config().connectorSettings(ConnectorType.GMAIL), ctx.app.config().dataDir())
                .clientSecretsPath();
    }

    @Override
    public void refresh() {
        List<Connector> all = ctx.app.connectorRegistry().all().stream().sorted(Comparator.comparing(Connector::id)).toList();
        Background.run(() -> all.stream().map(c -> new Snapshot(c, ConnectorsViewModel.of(c),
                c instanceof AuthorizableConnector ac && ac.isAuthorized() ? ac.authorizedAccount().orElse(null) : null,
                c instanceof AndroidWebhookConnector a ? ConnectorsViewModel.AndroidInfo.of(a) : null,
                c instanceof AndroidWebhookConnector ? LanAddresses.detect() : List.<LanAddresses.Candidate>of(),
                c instanceof AndroidWebhookConnector ? LanReceiverSetup.configuredLanIp(
                        ctx.app.config().connectorSettings(c.type())) : null,
                c.type() == ConnectorType.GMAIL ? gmailCredentialsFile() : null,
                c.type() == ConnectorType.GMAIL && GmailCredentials.hasValid(gmailCredentialsFile()))).toList(),
                this::render, e -> Ui.error("No se pudo leer el estado de los conectores", Ui.describe(e)));
    }

    private void render(List<Snapshot> all) {
        list.getChildren().clear();
        if (all.isEmpty()) {
            list.getChildren().add(Ui.text("No hay conectores activos. Por defecto arrancan Gmail y Android; "
                    + "alguien los desactivó con connectors.enabled=none en config.properties dentro de " + ctx.app.config().dataDir() + "."));
        }
        if (!ctx.boot.missingProviders().isEmpty()) {
            list.getChildren().add(Ui.text("⚠ Habilitados pero sin implementación disponible: " + ctx.boot.missingProviders()));
        }
        for (Snapshot snap : all) {
            list.getChildren().add(card(snap));
        }
    }

    private Node card(Snapshot snap) {
        Connector c = snap.connector();
        ConnectorsViewModel vm = snap.vm();
        Label name = new Label(vm.name() + "  ·  " + vm.status());
        name.getStyleClass().add("section-heading");
        VBox box = Ui.card("card-neutral", name, Ui.text("Qué hacer: " + vm.action()));
        if (!vm.detail().isBlank()) {
            box.getChildren().add(Ui.muted(vm.detail()));
        }
        if (snap.account() != null) {
            box.getChildren().add(Ui.muted("Cuenta autorizada: " + snap.account()));
        }
        ConnectorsViewModel.AndroidInfo info = snap.android();
        if (info != null) {
            box.getChildren().add(Ui.text("Dirección del receptor: "
                    + (info.endpoints().isEmpty() ? "no está escuchando" : String.join("  |  ", info.endpoints()))));
            box.getChildren().add(Ui.muted("Autenticación: " + (info.authMode().equals("token")
                    ? "token (Bearer, para MacroDroid)" : "firma HMAC") + " · HTTPS: " + (info.tls() ? "sí" : "no")));
            // Con IP de red local configurada, la advertencia de "sin HTTPS" se explica en la sección Wi-Fi (sin alarmar).
            for (String w : info.warnings()) {
                box.getChildren().add(snap.configuredLanIp() != null && w.contains("SIN HTTPS")
                        ? Ui.muted("ℹ Conexión local sin cifrado (HTTP): úsala solo en tu Wi-Fi de confianza.")
                        : Ui.text("⚠ " + w));
            }
            box.getChildren().add(Ui.muted(info.statsText()));
            if (info.previousSecretValidUntil() != null) {
                box.getChildren().add(Ui.muted("El secreto anterior sigue válido hasta "
                        + Formats.time(info.previousSecretValidUntil()) + "."));
            }
        }
        box.getChildren().add(Ui.muted("Última sincronización: " + vm.lastSuccess()));
        HBox buttons = new HBox(8);
        Button pause = new Button(vm.paused() ? "Reanudar" : "Pausar");
        pause.setOnAction(e -> act(() -> {
            if (vm.paused()) {
                c.resume();
            } else {
                c.pause();
            }
        }, "No se pudo cambiar el estado"));
        buttons.getChildren().add(pause);
        if (vm.canAuthorize()) {
            AuthorizableConnector a = (AuthorizableConnector) c;
            Button auth = new Button(vm.authorized() ? "Volver a autorizar" : "Autorizar " + vm.name());
            auth.setTooltip(new javafx.scene.control.Tooltip("Abre el navegador para que inicies sesión en Google."));
            auth.setOnAction(e -> {
                if (snap.gmailFile() != null && !snap.gmailCreds()) {
                    offerCredentialsLoad(snap.gmailFile());
                    return;
                }
                auth.setDisable(true);
                Ui.info("Autorización de " + vm.name(), "Se abrirá el navegador. Inicia sesión con el Gmail del negocio y concede "
                        + "el permiso de solo lectura. Si el navegador no se abre, en la ventana «Autorizar con Google» "
                        + "pulsa «Copiar enlace» y pégalo en Chrome.");
                Background.run(() -> {
                    a.authorize();
                    return Boolean.TRUE;
                }, ok -> {
                    com.vivanetpay.ui.OAuthLinkDialog.close();
                    Ui.info("Autorización", vm.name() + " quedó autorizado.");
                    refresh();
                    ctx.shell.onPreferencesChanged();
                }, err -> {
                    com.vivanetpay.ui.OAuthLinkDialog.close();
                    auth.setDisable(false);
                    Ui.error("No se pudo autorizar " + vm.name(), Ui.describe(err));
                    refresh();
                });
            });
            Button revoke = new Button("Revocar acceso");
            revoke.setDisable(!vm.authorized());
            revoke.setOnAction(e -> {
                if (Ui.confirm("Revocar acceso", "Se eliminará la autorización de " + vm.name()
                        + " y dejará de capturar pagos. ¿Continuar?")) {
                    act(a::revoke, "No se pudo revocar");
                }
            });
            buttons.getChildren().addAll(auth, revoke);
            if (snap.gmailFile() != null) {
                Button load = new Button(snap.gmailCreds() ? "Reemplazar credenciales…" : "Cargar archivo de credenciales…");
                load.setTooltip(new javafx.scene.control.Tooltip(
                        "Elige el archivo client_secret….json descargado de Google Cloud (App de escritorio)."));
                load.setOnAction(e -> loadCredentials(snap.gmailFile(), load));
                buttons.getChildren().add(load);
            }
        }
        if (vm.canTestReception()) {
            Button test = new Button("Probar recepción");
            test.setOnAction(e -> {
                test.setDisable(true);
                Background.run(() -> ConnectorsViewModel.runTest(c), msg -> {
                    Ui.info("Prueba de recepción", msg);
                    refresh();
                }, err -> {
                    test.setDisable(false);
                    Ui.error("La prueba falló", Ui.describe(err));
                });
            });
            buttons.getChildren().add(test);
        }
        if (c instanceof AndroidWebhookConnector android) {
            Button show = new Button("Mostrar secreto");
            show.setOnAction(e -> {
                if (Ui.confirm("Mostrar secreto", "El secreto es como una contraseña: quien lo tenga puede enviar avisos "
                        + "falsos a Vivanet Pay. Muéstralo solo si nadie más ve la pantalla. ¿Mostrarlo?")) {
                    Background.run(android::revealSecret,
                            secret -> showSecret("Secreto del receptor Android", null, secret),
                            err -> Ui.error("No se pudo leer el secreto", Ui.describe(err)));
                }
            });
            Button rotate = new Button("Rotar secreto");
            rotate.setOnAction(e -> {
                if (Ui.confirm("Rotar secreto", "Se generará un secreto nuevo. El anterior seguirá valiendo unos minutos "
                        + "para que actualices MacroDroid en el celular. ¿Rotar ahora?")) {
                    Background.run(android::rotateSecret, secret -> {
                        showSecret("Secreto nuevo", "Cópialo en la cabecera Authorization del celular: Bearer <secreto>. "
                                + "El anterior vale solo unos minutos.", secret);
                        refresh();
                    }, err -> Ui.error("No se pudo rotar el secreto", Ui.describe(err)));
                }
            });
            Button revokeSecret = new Button("Revocar secreto");
            revokeSecret.setOnAction(e -> {
                if (Ui.confirm("Revocar secreto", "El secreto actual dejará de funcionar DE INMEDIATO y se generará uno "
                        + "nuevo. El celular no podrá enviar avisos hasta que lo actualices. ¿Continuar?")) {
                    Background.run(android::revokeSecret, secret -> {
                        showSecret("Secreto nuevo", "El anterior ya no funciona.", secret);
                        refresh();
                    }, err -> Ui.error("No se pudo revocar el secreto", Ui.describe(err)));
                }
            });
            buttons.getChildren().addAll(show, rotate, revokeSecret);
        }
        box.getChildren().add(buttons);
        if (c instanceof AndroidWebhookConnector android) {
            box.getChildren().add(wifiSection(snap, android));
        }
        return box;
    }

    /** Sin credenciales: explica con la ruta exacta y ofrece cargar el archivo. */
    private void offerCredentialsLoad(Path file) {
        ButtonType load = new ButtonType("Cargar archivo de credenciales…", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        javafx.scene.control.Alert a = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                GmailCredentials.missingMessage(file), load, ButtonType.CLOSE);
        a.setTitle("Falta el archivo de credenciales de Google");
        a.setHeaderText("Falta el archivo de credenciales de Google");
        com.vivanetpay.ui.Theme.apply(a.getDialogPane());
        if (a.showAndWait().filter(b -> b == load).isPresent()) {
            loadCredentials(file, null);
        }
    }

    /** Elige un .json, lo valida y lo copia (en segundo plano) a la carpeta de datos. */
    private void loadCredentials(Path target, Button source) {
        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setTitle("Elige el archivo de credenciales de Google (client_secret….json)");
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Archivos JSON (*.json)", "*.json"));
        java.io.File f = fc.showOpenDialog(root.getScene() == null ? null : root.getScene().getWindow());
        if (f == null) {
            return;
        }
        if (source != null) {
            source.setDisable(true);
        }
        Background.run(() -> {
            GmailCredentials.install(f.toPath(), target);
            return Boolean.TRUE;
        }, ok -> {
            Ui.info("Credenciales de Google", "Credenciales cargadas. Ahora pulsa «Autorizar Gmail».");
            refresh();
        }, err -> {
            if (source != null) {
                source.setDisable(false);
            }
            Ui.error("No se pudieron cargar las credenciales", Ui.describe(err));
        });
    }

    /** "Recibir desde mi teléfono en esta Wi-Fi" (DP-03/DP-04): elegir la IP privada del PC y copiar la URL. */
    private Node wifiSection(Snapshot snap, AndroidWebhookConnector android) {
        Label head = new Label("Recibir desde mi teléfono en esta Wi‑Fi");
        head.getStyleClass().add("section-heading");
        VBox sec = new VBox(8, head);
        sec.setPadding(new Insets(10, 0, 0, 0));
        sec.getChildren().add(Ui.muted("El teléfono y este computador deben estar en la misma Wi‑Fi. No se usa ningún "
                + "servicio en la nube ni se abre nada hacia Internet."));
        int port = ctx.app.config().getInt("connector.android.port",
                com.vivanetpay.integration.android.AndroidWebhookConfig.DEFAULT_PORT);
        String configured = snap.configuredLanIp();
        boolean stale = com.vivanetpay.app.LanIpWatcher.evaluate(configured, snap.lan()) != null;
        if (stale && !snap.lan().isEmpty()) {
            Label warn = Ui.text("⚠ La IP del computador cambió: Vivanet Pay escuchaba en " + configured + ", pero ahora el "
                    + "computador tiene " + snap.lan().getFirst().ip() + ". Elige la red nueva, pulsa «Usar esta red» y "
                    + "pega la dirección nueva en MacroDroid.");
            sec.getChildren().add(warn);
        }
        if (configured != null && !stale) {
            String url = LanReceiverSetup.webhookUrl(configured, port, android.tlsEnabled());
            sec.getChildren().add(Ui.text("Recibiendo en la Wi‑Fi. Dirección para MacroDroid:"));
            sec.getChildren().add(urlRow(url));
            Button off = new Button("Volver a solo este equipo");
            off.setOnAction(e -> {
                if (Ui.confirm("Dejar de recibir desde el teléfono", "El receptor volverá a escuchar solo en este "
                        + "computador y el teléfono no podrá enviar avisos hasta que lo vuelvas a activar. ¿Continuar?")) {
                    act(() -> LanReceiverSetup.revert(ctx.app), "No se pudo cambiar la red del receptor");
                }
            });
            sec.getChildren().add(off);
        } else if (snap.lan().isEmpty()) {
            sec.getChildren().add(Ui.text("No encontré una red Wi‑Fi o cable privada conectada. Conecta el computador a "
                    + "tu Wi‑Fi y pulsa «Buscar de nuevo»."));
        } else {
            javafx.scene.control.ComboBox<LanAddresses.Candidate> pick = new javafx.scene.control.ComboBox<>();
            pick.getItems().setAll(snap.lan());
            pick.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(LanAddresses.Candidate c) {
                    return c == null ? "" : c.label();
                }

                @Override
                public LanAddresses.Candidate fromString(String s) {
                    return null;
                }
            });
            pick.getSelectionModel().selectFirst();
            Button use = new Button("Usar esta red");
            use.setOnAction(e -> {
                LanAddresses.Candidate sel = pick.getValue();
                if (sel == null) {
                    return;
                }
                use.setDisable(true);
                Background.run(() -> LanReceiverSetup.apply(ctx.app, sel.ip()), url -> {
                    refresh();
                    ctx.shell.onPreferencesChanged();
                    showUrl(url);
                }, err -> {
                    use.setDisable(false);
                    Ui.error("No se pudo activar la recepción en la Wi‑Fi", Ui.describe(err));
                    refresh();
                });
            });
            sec.getChildren().add(new HBox(8, pick, use));
        }
        Button rescan = new Button("Buscar de nuevo");
        rescan.setOnAction(e -> refresh());
        sec.getChildren().add(rescan);
        sec.getChildren().add(Ui.muted("ℹ Dentro de tu Wi‑Fi la conexión no va cifrada (HTTP). Es normal en una red de "
                + "confianza; evita redes públicas o compartidas."));
        sec.getChildren().add(Ui.muted("Windows puede pedir permiso para el puerto " + port + ". Si el teléfono no "
                + "conecta, permite ese puerto en el Firewall solo para redes privadas (ver docs/MACRODROID.md)."));
        return sec;
    }

    private Node urlRow(String url) {
        TextField field = new TextField(url);
        field.setEditable(false);
        field.setPrefColumnCount(34);
        Button copy = new Button("Copiar");
        copy.setOnAction(e -> {
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(url);
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
            copy.setText("Copiado");
        });
        return new HBox(8, field, copy);
    }

    private void showUrl(String url) {
        VBox content = new VBox(10, Ui.text("Pega esta dirección en MacroDroid (acción HTTP Request, método POST):"),
                urlRow(url), Ui.muted("Usa la misma dirección siempre que el computador conserve su IP. Si cambias de "
                        + "Wi‑Fi o el router asigna otra IP, vuelve a esta pantalla."));
        Dialog<Void> d = new Dialog<>();
        d.setTitle("Recibir desde mi teléfono");
        d.setHeaderText("Listo: el receptor escucha en tu Wi‑Fi");
        d.getDialogPane().setContent(content);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    /** Muestra el secreto oculto por defecto; al cerrar se borra de memoria y de los controles. Nunca se registra. */
    private void showSecret(String title, String note, char[] secret) {
        PasswordField hidden = new PasswordField();
        hidden.setText(new String(secret));
        hidden.setEditable(false);
        TextField visible = new TextField();
        visible.setEditable(false);
        visible.setManaged(false);
        visible.setVisible(false);
        CheckBox reveal = new CheckBox("Mostrar en pantalla");
        reveal.selectedProperty().addListener((o, was, now) -> {
            if (now) {
                visible.setText(hidden.getText());
            } else {
                visible.clear();
            }
            visible.setVisible(now);
            visible.setManaged(now);
            hidden.setVisible(!now);
            hidden.setManaged(!now);
        });
        Button copy = new Button("Copiar");
        copy.setOnAction(e -> {
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(hidden.getText());
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
        });
        VBox content = new VBox(10);
        if (note != null) {
            content.getChildren().add(Ui.text(note));
        }
        content.getChildren().addAll(hidden, visible, new HBox(10, reveal, copy),
                Ui.muted("No lo compartas ni lo envíes por mensajes. Vivanet Pay nunca lo escribe en los registros."));
        Dialog<Void> d = new Dialog<>();
        d.setTitle(title);
        d.setHeaderText(title);
        d.getDialogPane().setContent(content);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        try {
            d.showAndWait();
        } finally {
            SecretBytes.wipe(secret);
            hidden.clear();
            visible.clear();
        }
    }

    private interface Throwing {
        void run() throws Exception;
    }

    private void act(Throwing work, String failTitle) {
        Background.run(() -> {
            work.run();
            return Boolean.TRUE;
        }, ok -> {
            refresh();
            ctx.shell.onPreferencesChanged();
        }, e -> Ui.error(failTitle, Ui.describe(e)));
    }
}
