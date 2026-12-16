package com.vivanetpay.ui;

import com.vivanetpay.domain.EventStatus;
import com.vivanetpay.reporting.DashboardSummary;
import com.vivanetpay.reporting.HistoryRow;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * Ventana pequeña, siempre encima, en la esquina inferior derecha: total confirmado del día, último pago y
 * pendientes por verificar. Es opcional (Tablero → «Ventana pequeña» o el menú de la bandeja) y se puede
 * arrastrar a cualquier esquina. Todo se usa en el hilo de JavaFX.
 */
public final class MiniWindow {
    /** Margen con el borde de la pantalla. */
    private static final double MARGIN = 12;

    /** Textos que muestra la ventana (función pura, se prueba sin JavaFX). */
    public record Lines(String total, String count, String last, String pending) {
        public static Lines of(DashboardSummary s) {
            if (s == null) {
                return new Lines("—", "Cargando…", "", "");
            }
            String last = "Sin pagos hoy todavía";
            HistoryRow r = s.lastMovement();
            if (r != null) {
                StringBuilder b = new StringBuilder("Último: ").append(Formats.money(r.amount()));
                if (r.sender() != null && !r.sender().isBlank()) {
                    b.append(" · ").append(r.sender().strip());
                }
                String when = Formats.time(r.occurredAt());
                int space = when.lastIndexOf(' ');
                if (space > 0 && when.length() - space > 5) {
                    when = when.substring(space + 1, space + 6); // solo HH:mm
                }
                b.append(" · ").append(when);
                if (r.status() == EventStatus.PENDIENTE_REVISION) {
                    b.append(" (por verificar)");
                }
                last = b.toString();
            }
            String pending = s.pendingReviewCount() > 0
                    ? "⚠ " + s.pendingReviewCount() + (s.pendingReviewCount() == 1 ? " pago" : " pagos") + " por verificar"
                    : "";
            return new Lines(Formats.money(s.confirmedTotal()), "✔ Confirmado hoy · " + Formats.count(s.confirmedCount()),
                    last, pending);
        }
    }

    private final Stage stage = new Stage();
    private final Label total = new Label("—");
    private final Label count = new Label("Cargando…");
    private final Label last = new Label();
    private final Label pending = new Label();
    private double dragX;
    private double dragY;
    private boolean placed;

    /**
     * @param onOpen abre la ventana principal
     * @param onClose el usuario cerró la ventana pequeña con la ×
     */
    public MiniWindow(Runnable onOpen, Runnable onClose) {
        stage.initStyle(StageStyle.UTILITY);
        stage.setTitle("Vivanet Pay");
        stage.setAlwaysOnTop(true);
        stage.setResizable(false);

        total.getStyleClass().add("mini-total");
        count.getStyleClass().add("muted");
        last.setWrapText(true);
        last.setMaxWidth(260);
        pending.getStyleClass().add("mini-pending");
        pending.managedProperty().bind(pending.textProperty().isNotEmpty());
        pending.visibleProperty().bind(pending.managedProperty());

        Button open = new Button("Abrir");
        open.setOnAction(e -> onOpen.run());
        open.setTooltip(new Tooltip("Abrir la ventana completa de Vivanet Pay"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(8, pending, spacer, open);
        bottom.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(4, count, total, last, bottom);
        box.getStyleClass().add("mini-window");
        box.setPadding(new Insets(10, 12, 10, 12));
        box.setPrefWidth(290);
        // arrastrar desde cualquier parte para llevarla a otra esquina
        box.setOnMousePressed(e -> {
            dragX = e.getScreenX() - stage.getX();
            dragY = e.getScreenY() - stage.getY();
        });
        box.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - dragX);
            stage.setY(e.getScreenY() - dragY);
        });
        box.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                onOpen.run();
            }
        });
        Tooltip.install(box, new Tooltip("Doble clic: abrir Vivanet Pay. Arrastra para moverla."));

        Scene scene = new Scene(box);
        Theme.apply(scene);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> onClose.run());
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    public void show() {
        if (!stage.isShowing()) {
            stage.show();
            if (!placed) {
                placeBottomRight();
                placed = true;
            }
        }
    }

    public void hide() {
        stage.hide();
    }

    public void update(DashboardSummary s) {
        Lines l = Lines.of(s);
        total.setText(l.total());
        count.setText(l.count());
        last.setText(l.last());
        pending.setText(l.pending());
        stage.sizeToScene();
    }

    private void placeBottomRight() {
        stage.sizeToScene();
        Rectangle2D v = Screen.getPrimary().getVisualBounds();
        stage.setX(v.getMaxX() - stage.getWidth() - MARGIN);
        stage.setY(v.getMaxY() - stage.getHeight() - MARGIN);
    }
}
