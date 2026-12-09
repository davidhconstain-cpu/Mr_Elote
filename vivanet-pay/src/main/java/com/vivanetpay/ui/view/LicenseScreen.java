package com.vivanetpay.ui.view;

import com.vivanetpay.licensing.LicenseInfo;
import com.vivanetpay.licensing.LicenseService;
import com.vivanetpay.licensing.LicenseStatus;
import com.vivanetpay.domain.AppTime;
import com.vivanetpay.ui.Background;
import com.vivanetpay.ui.Ui;
import com.vivanetpay.ui.UiContext;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Licencia (DP-07): estado de la prueba o licencia, código de equipo y activación con código. */
public final class LicenseScreen implements Screen {
    private final UiContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final Label status = Ui.heading("");
    private final Label message = Ui.text("");
    private final Label details = Ui.muted("");
    private final Label equipment = Ui.title("…");
    private final Label result = Ui.text("");
    private final VBox statusCard;
    private final TextArea code = new TextArea();
    private final Button activate = new Button("Activar");

    public LicenseScreen(UiContext ctx) {
        this.ctx = ctx;
        statusCard = Ui.card("card-neutral", status, message, details);
        Ui.named(equipment, "Código de equipo");
        equipment.setStyle("-fx-font-family: 'Consolas', monospace;");
        Button copy = new Button("Copiar código de equipo");
        copy.setOnAction(e -> {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(equipment.getText());
            Clipboard.getSystemClipboard().setContent(cc);
            result.setText("Código de equipo copiado. Pégalo en el mensaje al proveedor.");
        });
        code.setPromptText("Pega aquí el código de activación (empieza por VP1.)");
        code.setWrapText(true);
        code.setPrefRowCount(4);
        Ui.named(code, "Código de activación");
        activate.setDefaultButton(false);
        activate.setOnAction(e -> activate());
        result.setWrapText(true);

        VBox content = new VBox(10, Ui.title("Licencia"), statusCard,
                Ui.heading("1. Código de este equipo"),
                Ui.muted("Envíaselo al proveedor al pagar. Cada código de activación sirve solo para este equipo."),
                new HBox(10, equipment, copy),
                Ui.heading("2. Activar o renovar"),
                Ui.muted("Pega el código que te envió el proveedor (por WhatsApp o correo) y pulsa Activar. "
                        + "Para renovar haz lo mismo con el código nuevo: no se pierde el historial."),
                code, new HBox(10, activate), result,
                Ui.heading("Qué pasa si vence"),
                Ui.muted("Sin licencia vigente se detiene la captura de pagos nuevos (Gmail y celular). El historial, "
                        + "los reportes y las exportaciones siguen disponibles. Después de vencer la licencia pagada "
                        + "hay " + LicenseService.GRACE.toDays() + " días de gracia para renovar."));
        content.setPadding(new Insets(18));
        root.setContent(content);
        root.setFitToWidth(true);
    }

    @Override
    public String id() {
        return "license";
    }

    @Override
    public String title() {
        return "Licencia";
    }

    @Override
    public Node node() {
        return root;
    }

    @Override
    public void refresh() {
        Background.run(() -> ctx.app.licenseService().check(), this::show,
                e -> message.setText("No se pudo leer la licencia: " + Ui.describe(e)));
    }

    private void show(LicenseInfo li) {
        status.setText(li.status().label() + (li.status().allowsCapture() ? " — capturando pagos" : " — captura detenida"));
        message.setText(li.message());
        StringBuilder sb = new StringBuilder("Plan: ").append(li.planLabel());
        if (li.customer() != null && !li.customer().isBlank()) {
            sb.append(" · Negocio: ").append(li.customer());
        }
        if (li.licenseExpiresAt() == null) {
            sb.append(" · Prueba iniciada el ").append(AppTime.format(li.trialStartedAt()).substring(0, 10));
        }
        details.setText(sb.toString());
        equipment.setText(li.equipmentCode());
        statusCard.getStyleClass().removeAll("card-ok", "card-warn", "card-neutral");
        statusCard.getStyleClass().add(!li.status().allowsCapture() || li.expiringSoon() ? "card-warn"
                : li.status() == LicenseStatus.ACTIVA ? "card-ok" : "card-neutral");
    }

    private void activate() {
        String text = code.getText();
        if (text == null || text.isBlank()) {
            result.setText("Pega primero el código de activación.");
            return;
        }
        activate.setDisable(true);
        result.setText("Verificando…");
        Background.run(() -> ctx.app.licenseService().activate(text), r -> {
            activate.setDisable(false);
            switch (r) {
                case LicenseService.ActivationResult.Activated a -> {
                    code.clear();
                    result.setText("✔ Licencia activada. " + a.info().message());
                    show(a.info());
                    if (ctx.shell != null) {
                        ctx.shell.onLicenseChanged(a.info());
                    }
                }
                case LicenseService.ActivationResult.Rejected rej -> result.setText("✖ " + rej.reason());
            }
        }, e -> {
            activate.setDisable(false);
            result.setText("No se pudo activar: " + Ui.describe(e));
        });
    }
}
