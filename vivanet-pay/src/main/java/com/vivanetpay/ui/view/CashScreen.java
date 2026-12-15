package com.vivanetpay.ui.view;

import com.vivanetpay.cash.CashShift;
import com.vivanetpay.cash.CashShiftService;
import com.vivanetpay.domain.AppTime;
import com.vivanetpay.summary.DailySummaryScheduler;
import com.vivanetpay.ui.Background;
import com.vivanetpay.ui.Formats;
import com.vivanetpay.ui.Ui;
import com.vivanetpay.ui.UiContext;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/** Caja: turnos con cierre y cuadre, y resumen diario por correo al dueño. */
public final class CashScreen implements Screen {
    private final UiContext ctx;
    private final ScrollPane root = new ScrollPane();

    // Turno
    private final Label shiftTitle = Ui.heading("");
    private final Label shiftTotals = Ui.text("");
    private final Label shiftBanks = Ui.muted("");
    private final TextField cashier = Ui.named(new TextField(), "Nombre del cajero");
    private final Button openBtn = new Button("Abrir turno");
    private final TextField declared = Ui.named(new TextField(), "Total registrado por el cajero");
    private final TextField note = Ui.named(new TextField(), "Observación del cierre");
    private final Button closeBtn = new Button("Cerrar turno");
    private final VBox openBox;
    private final VBox closeBox;
    private final Label shiftMsg = Ui.text("");
    private final TextArea closeText = new TextArea();
    private final VBox closeResult;
    private final TableView<CashShift> history = Ui.table("Últimos cierres de caja", "Todavía no hay cierres de caja.");
    private Long openShiftId;

    // Resumen diario
    private final TextField business = Ui.named(new TextField(), "Nombre del negocio");
    private final TextField emails = Ui.named(new TextField(), "Correo del dueño");
    private final ComboBox<String> hour = new ComboBox<>();
    private final CheckBox enabled = new CheckBox("Enviar el resumen todos los días");
    private final Label authStatus = Ui.text("");
    private final Button authBtn = new Button("Autorizar envío con Gmail");
    private final Label summaryMsg = Ui.text("");
    private final TextArea summaryText = new TextArea();
    private final CheckBox autoClose = new CheckBox("Cerrar el turno automáticamente a las");
    private final ComboBox<String> autoCloseHour = new ComboBox<>();
    private final Label autoCloseMsg = Ui.muted("");
    private boolean loadingAutoClose;

    public CashScreen(UiContext ctx) {
        this.ctx = ctx;
        cashier.setPromptText("Nombre de quien atiende (ej. Juan)");
        cashier.setPrefColumnCount(22);
        openBtn.setOnAction(e -> openShift());
        cashier.setOnAction(e -> openShift());
        openBox = new VBox(8, Ui.muted("Abre un turno al empezar a atender. Al cerrarlo verás cuántas transferencias "
                + "llegaron en ese turno y si cuadra con lo que registró el cajero."), new HBox(8, cashier, openBtn));

        declared.setPromptText("Ej. 1.250.000 (opcional)");
        declared.setPrefColumnCount(16);
        note.setPromptText("Observación (opcional)");
        note.setPrefColumnCount(26);
        closeBtn.setOnAction(e -> closeShift());
        closeBox = new VBox(8, Ui.muted("Para cuadrar, escribe cuánto vendió el cajero por transferencia según su "
                + "registro (caja, cuaderno o sistema). Si lo dejas vacío, el cierre solo muestra lo recibido."),
                new HBox(8, declared, note), closeBtn);

        closeText.setEditable(false);
        closeText.setWrapText(true);
        closeText.setPrefRowCount(10);
        Button copyClose = new Button("Copiar para WhatsApp");
        copyClose.setOnAction(e -> copy(closeText.getText(), shiftMsg));
        closeResult = new VBox(8, Ui.heading("Cierre"), closeText, copyClose);
        hide(closeResult);

        history.getColumns().add(Ui.col("Cajero", 120, CashShift::cashier));
        history.getColumns().add(Ui.col("Desde", 150, s -> Formats.time(s.openedAt())));
        history.getColumns().add(Ui.col("Hasta", 150, s -> Formats.time(s.closedAt())));
        history.getColumns().add(Ui.col("Confirmado", 120, s -> Formats.money(s.confirmedTotal())
                + " (" + (s.confirmedCount() == null ? 0 : s.confirmedCount()) + ")"));
        history.getColumns().add(Ui.col("Registrado", 110, s -> s.declaredTotal() == null ? Formats.NONE
                : Formats.money(s.declaredTotal())));
        history.getColumns().add(Ui.col("Cuadre", 150, CashScreen::differenceText));
        history.setPrefHeight(170);
        history.getSelectionModel().selectedItemProperty().addListener((o, a, s) -> {
            if (s != null) {
                showClose(s);
            }
        });

        // Cierre automático del turno
        for (int h = 0; h <= 8; h++) {
            autoCloseHour.getItems().add(String.format("%02d:00", h));
            autoCloseHour.getItems().add(String.format("%02d:30", h));
        }
        autoCloseHour.setValue("03:00");
        Ui.named(autoCloseHour, "Hora del cierre automático");
        autoClose.setOnAction(e -> saveAutoClose());
        autoCloseHour.setOnAction(e -> saveAutoClose());

        // Resumen diario
        business.setPromptText("Nombre del negocio (aparece en el resumen)");
        business.setPrefColumnCount(26);
        emails.setPromptText("correo@ejemplo.com (hasta 3, separados por coma)");
        emails.setPrefColumnCount(30);
        for (int h = 6; h <= 23; h++) {
            hour.getItems().add(String.format("%02d:00", h));
            hour.getItems().add(String.format("%02d:30", h));
        }
        hour.setValue("21:00");
        Ui.named(hour, "Hora de envío");
        Button save = new Button("Guardar");
        save.setOnAction(e -> saveSummary());
        authBtn.setOnAction(e -> toggleAuth());
        Button view = new Button("Ver resumen de hoy");
        view.setOnAction(e -> viewSummary());
        Button copySummary = new Button("Copiar para WhatsApp");
        copySummary.setOnAction(e -> copy(summaryText.getText(), summaryMsg));
        Button sendNow = new Button("Enviar ahora");
        sendNow.setOnAction(e -> sendNow());
        summaryText.setEditable(false);
        summaryText.setWrapText(true);
        summaryText.setPrefRowCount(14);
        hide(summaryText);
        summaryMsg.setWrapText(true);
        shiftMsg.setWrapText(true);

        VBox shiftCard = Ui.card("card-neutral", shiftTitle, shiftTotals, shiftBanks);
        VBox content = new VBox(10, Ui.title("Caja"),
                Ui.heading("Turno actual"), shiftCard, openBox, closeBox, shiftMsg, closeResult,
                new HBox(8, autoClose, autoCloseHour), autoCloseMsg,
                Ui.heading("Últimos cierres"), Ui.muted("Selecciona uno para ver el detalle y copiarlo."), history,
                Ui.heading("Resumen diario al dueño"),
                Ui.muted("Cada día a la hora elegida se envía un correo con lo recibido, los cierres de caja y lo que "
                        + "falta revisar. Se envía desde el Gmail del negocio, con un permiso aparte solo para enviar."),
                new HBox(8, Ui.text("Negocio:"), business), new HBox(8, Ui.text("Enviar a:"), emails),
                new HBox(8, Ui.text("Hora:"), hour, enabled, save),
                new HBox(8, authStatus, authBtn),
                new HBox(8, view, copySummary, sendNow), summaryMsg, summaryText);
        content.setPadding(new Insets(18));
        root.setContent(content);
        root.setFitToWidth(true);
    }

    @Override
    public String id() {
        return "cash";
    }

    @Override
    public String title() {
        return "Caja";
    }

    @Override
    public Node node() {
        return root;
    }

    private record Snapshot(Optional<CashShiftService.LiveShift> live, List<CashShift> recent,
                            DailySummaryScheduler.Config config, boolean authorized,
                            com.vivanetpay.cash.CashAutoClose.Config autoCloseConfig) {
    }

    @Override
    public void refresh() {
        Background.run(() -> new Snapshot(ctx.app.cashShiftService().live(),
                        ctx.app.cashShiftService().recentClosed(30), ctx.app.dailySummaryScheduler().config(),
                        ctx.app.summaryMailer().isAuthorized(), ctx.app.cashAutoClose().config()),
                this::show, e -> shiftMsg.setText("No se pudo leer la caja: " + Ui.describe(e)));
    }

    private boolean configLoaded;

    private void show(Snapshot s) {
        if (s.live().isPresent()) {
            var l = s.live().get();
            openShiftId = l.shift().id();
            shiftTitle.setText("Turno de " + l.shift().cashier() + " desde " + Formats.time(l.shift().openedAt()));
            shiftTotals.setText("Confirmadas: " + l.totals().confirmedCount() + " por "
                    + Formats.money(l.totals().confirmedTotal())
                    + (l.totals().unconfirmedCount() > 0 ? "   ·   Por verificar: " + l.totals().unconfirmedCount()
                    + " por " + Formats.money(l.totals().unconfirmedTotal()) : ""));
            shiftBanks.setText(CashShiftService.byBankText(l.totals().byBank()));
            hide(openBox);
            show(closeBox);
        } else {
            openShiftId = null;
            shiftTitle.setText("No hay un turno abierto");
            shiftTotals.setText("");
            shiftBanks.setText("");
            show(openBox);
            hide(closeBox);
        }
        for (Label l : new Label[]{shiftTotals, shiftBanks}) {
            if (l.getText() == null || l.getText().isBlank()) {
                hide(l);
            } else {
                show(l);
            }
        }
        history.getItems().setAll(s.recent());
        if (!configLoaded) {
            configLoaded = true;
            business.setText(s.config().businessName());
            emails.setText(String.join(", ", s.config().to()));
            String t = s.config().time().toString();
            if (!hour.getItems().contains(t)) {
                hour.getItems().add(t);
            }
            hour.setValue(t);
            enabled.setSelected(s.config().enabled());
            loadingAutoClose = true;
            String at = String.format("%02d:%02d", s.autoCloseConfig().time().getHour(),
                    s.autoCloseConfig().time().getMinute());
            if (!autoCloseHour.getItems().contains(at)) {
                autoCloseHour.getItems().add(at);
            }
            autoCloseHour.setValue(at);
            autoClose.setSelected(s.autoCloseConfig().enabled());
            loadingAutoClose = false;
            autoCloseMsg.setText(autoCloseText(s.autoCloseConfig().enabled(), at));
        }
        showAuth(s.authorized());
    }

    private void showAuth(boolean authorized) {
        authStatus.setText(authorized ? "✔ Envío autorizado." : "Falta autorizar el envío desde el Gmail del negocio.");
        authBtn.setText(authorized ? "Quitar autorización de envío" : "Autorizar envío con Gmail");
        authBtn.setUserData(authorized);
    }

    private void openShift() {
        String name = cashier.getText();
        openBtn.setDisable(true);
        Background.run(() -> ctx.app.cashShiftService().open(name, ctx.actor()), s -> {
            openBtn.setDisable(false);
            cashier.clear();
            hide(closeResult);
            shiftMsg.setText("Turno abierto para " + s.cashier() + ".");
            refresh();
        }, e -> {
            openBtn.setDisable(false);
            shiftMsg.setText("✖ " + Ui.describe(e));
        });
    }

    private void closeShift() {
        if (openShiftId == null) {
            return;
        }
        Long amount;
        try {
            amount = parseAmount(declared.getText());
        } catch (NumberFormatException ex) {
            shiftMsg.setText("✖ Escribe el valor registrado solo con números (ej. 1.250.000).");
            return;
        }
        if (!Ui.confirm("Cerrar turno", "¿Cerrar el turno ahora? Los totales quedan fijos y se puede abrir otro.")) {
            return;
        }
        long id = openShiftId;
        String n = note.getText();
        closeBtn.setDisable(true);
        Background.run(() -> ctx.app.cashShiftService().close(id, amount, n, ctx.actor()), s -> {
            closeBtn.setDisable(false);
            declared.clear();
            note.clear();
            shiftMsg.setText("Turno cerrado. " + differenceText(s));
            showClose(s);
            refresh();
        }, e -> {
            closeBtn.setDisable(false);
            shiftMsg.setText("✖ " + Ui.describe(e));
        });
    }

    private void showClose(CashShift s) {
        closeText.setText(CashShiftService.summaryText(s, business.getText()));
        show(closeResult);
    }

    static String differenceText(CashShift s) {
        Long d = s.difference();
        if (d == null) {
            return "Sin registro del cajero";
        }
        return d == 0 ? "✔ Cuadra" : d > 0 ? "⚠ Faltan " + Formats.money(d) : "Sobran " + Formats.money(-d);
    }

    /** «$1.250.000», «1250000», «1.250.000» → 1250000. Vacío → null. */
    static Long parseAmount(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String t = text.strip().replace("$", "").replace(" ", "");
        if (!t.matches("\\d{1,3}(\\.\\d{3})*|\\d+")) {
            throw new NumberFormatException(text);
        }
        return Long.parseLong(t.replace(".", ""));
    }

    private void saveSummary() {
        boolean on = enabled.isSelected();
        String to = emails.getText();
        LocalTime time = LocalTime.parse(hour.getValue());
        String name = business.getText();
        Background.run(() -> {
            ctx.app.dailySummaryScheduler().save(on, to, time, name);
            return ctx.app.dailySummaryScheduler().config();
        }, c -> {
            emails.setText(String.join(", ", c.to()));
            summaryMsg.setText(c.enabled() ? "Guardado. El resumen se enviará todos los días a las " + c.time()
                    + " a " + String.join(", ", c.to()) + "." : "Guardado. El envío automático está apagado.");
            if (c.enabled() && !ctx.app.summaryMailer().isAuthorized()) {
                summaryMsg.setText(summaryMsg.getText() + " Falta pulsar «Autorizar envío con Gmail».");
            }
        }, e -> summaryMsg.setText("✖ " + Ui.describe(e)));
    }

    private void toggleAuth() {
        boolean authorized = Boolean.TRUE.equals(authBtn.getUserData());
        if (authorized && !Ui.confirm("Quitar autorización", "Vivanet Pay dejará de poder enviar el resumen por "
                + "correo. La lectura de pagos de Gmail no cambia. ¿Continuar?")) {
            return;
        }
        authBtn.setDisable(true);
        summaryMsg.setText(authorized ? "Quitando autorización…" : "Se abrió el navegador: entra con el Gmail del "
                + "negocio y acepta «Enviar correo electrónico en tu nombre». Tienes 5 minutos. Si no se abrió, usa "
                + "«Copiar enlace» en la ventana «Autorizar con Google».");
        Background.run(() -> {
            if (authorized) {
                ctx.app.summaryMailer().revoke();
            } else {
                ctx.app.summaryMailer().authorize();
            }
            return ctx.app.summaryMailer().isAuthorized();
        }, ok -> {
            com.vivanetpay.ui.OAuthLinkDialog.close();
            authBtn.setDisable(false);
            showAuth(ok);
            summaryMsg.setText(ok ? "✔ Envío autorizado. Pulsa «Enviar ahora» para probar." : "Autorización quitada.");
        }, e -> {
            com.vivanetpay.ui.OAuthLinkDialog.close();
            authBtn.setDisable(false);
            summaryMsg.setText("✖ " + Ui.describe(e));
        });
    }

    private static String autoCloseText(boolean on, String at) {
        return on ? "Si a las " + at + " sigue abierto un turno, se cierra solo (sin cuadre del cajero) y queda en "
                + "Últimos cierres." : "El turno solo se cierra cuando alguien pulsa «Cerrar turno».";
    }

    private void saveAutoClose() {
        if (loadingAutoClose || autoCloseHour.getValue() == null) {
            return;
        }
        boolean on = autoClose.isSelected();
        String at = autoCloseHour.getValue();
        LocalTime time = LocalTime.parse(at);
        Background.run(() -> {
            ctx.app.cashAutoClose().save(on, time);
            return Boolean.TRUE;
        }, ok -> autoCloseMsg.setText("Guardado. " + autoCloseText(on, at)),
                e -> autoCloseMsg.setText("✖ No se pudo guardar: " + Ui.describe(e)));
    }

    private void viewSummary() {
        String name = business.getText();
        Background.run(() -> ctx.app.dailySummaryService().today().text(name), t -> {
            summaryText.setText(t);
            show(summaryText);
        }, e -> summaryMsg.setText("✖ " + Ui.describe(e)));
    }

    private void sendNow() {
        summaryMsg.setText("Enviando…");
        Background.run(() -> ctx.app.dailySummaryScheduler().sendNow(AppTime.localDate(ctx.app.clock().instant())),
                o -> summaryMsg.setText(switch (o) {
                    case DailySummaryScheduler.Outcome.Sent s -> "✔ Resumen de hoy enviado a " + String.join(", ", s.to())
                            + ". Revisa la bandeja de entrada (o Spam la primera vez).";
                    case DailySummaryScheduler.Outcome.NotAuthorized n ->
                            "✖ Falta pulsar «Autorizar envío con Gmail».";
                    case DailySummaryScheduler.Outcome.Failed f -> "✖ " + f.message();
                    case DailySummaryScheduler.Outcome.Nothing n -> "";
                }), e -> summaryMsg.setText("✖ " + Ui.describe(e)));
    }

    private static void copy(String text, Label msg) {
        if (text == null || text.isBlank()) {
            return;
        }
        ClipboardContent cc = new ClipboardContent();
        cc.putString(text);
        Clipboard.getSystemClipboard().setContent(cc);
        msg.setText("Copiado. Pégalo en WhatsApp.");
    }

    private static void show(Node n) {
        n.setVisible(true);
        n.setManaged(true);
    }

    private static void hide(Node n) {
        n.setVisible(false);
        n.setManaged(false);
    }
}
