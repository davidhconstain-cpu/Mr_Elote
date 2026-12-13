package com.vivanetpay.ui;

import com.vivanetpay.integration.gmail.OAuthBrowser;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Ventana (no modal) con el enlace de autorización de Google. Aparece cada vez que se autoriza Gmail, para que el
 * usuario pueda copiarlo y pegarlo en Chrome si el navegador no se abrió solo. Se cierra al terminar la autorización.
 */
public final class OAuthLinkDialog {

    private static Stage current;

    private OAuthLinkDialog() {
    }

    /** Registra la ventana como receptora de los enlaces de autorización. Llamar una vez al iniciar la interfaz. */
    public static void install() {
        OAuthBrowser.setLinkListener(url -> Platform.runLater(() -> show(url)));
    }

    static void show(String url) {
        close();
        Label info = new Label("Se está abriendo el navegador para entrar con Google. Si no se abrió, pulsa "
                + "«Copiar enlace», abre Chrome y pégalo en la barra de direcciones. Tienes 5 minutos.");
        info.setWrapText(true);
        TextArea link = new TextArea(url);
        link.setEditable(false);
        link.setWrapText(true);
        link.setPrefRowCount(5);
        Label msg = new Label();
        Button copy = new Button("Copiar enlace");
        copy.setDefaultButton(true);
        copy.setOnAction(e -> {
            ClipboardContent c = new ClipboardContent();
            c.putString(url);
            Clipboard.getSystemClipboard().setContent(c);
            msg.setText("✔ Enlace copiado. Pégalo en Chrome con Ctrl+V.");
        });
        Button open = new Button("Abrir navegador otra vez");
        open.setOnAction(e -> {
            boolean ok = OAuthBrowser.open(url);
            msg.setText(ok ? "Se pidió a Windows abrir el navegador." : "No se pudo abrir: usa «Copiar enlace».");
        });
        Button closeBtn = new Button("Cerrar");
        closeBtn.setOnAction(e -> close());
        VBox box = new VBox(10, info, link, new HBox(8, copy, open, closeBtn), msg);
        box.setPadding(new Insets(16));
        Stage s = new Stage();
        s.setTitle("Autorizar con Google");
        Scene scene = new Scene(box, 560, 300);
        Theme.apply(scene);
        s.setScene(scene);
        s.setAlwaysOnTop(true);
        current = s;
        s.show();
    }

    /** Cierra la ventana del enlace si está abierta (al terminar o fallar la autorización). */
    public static void close() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(OAuthLinkDialog::close);
            return;
        }
        if (current != null) {
            current.close();
            current = null;
        }
    }
}
