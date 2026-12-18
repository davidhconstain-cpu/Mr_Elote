package com.vivanetpay.ui;

import com.vivanetpay.domain.EventStatus;
import com.vivanetpay.reporting.DashboardSummary;
import com.vivanetpay.reporting.HistoryRow;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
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
            return new Lines(Formats.money(s.confirmedTotal()), "Confirmado hoy · " + Formats.count(s.confirmedCount()),
                    last, pending);
        }
    }

    private final Stage stage = new Stage();
    /** Dueña invisible: así la ventana pequeña no ocupa un botón en la barra de tareas de Windows. */
    private final Stage owner = new Stage();
    private final VBox box = new VBox(8);
    private final Label total = new Label("—");
    private final Label count = new Label("Cargando…");
    private final Label last = new Label();
    private final Label pending = new Label();
    private final Label state = new Label("Conectado");
    private double dragX;
    private double dragY;
    private boolean placed;

    /**
     * @param onOpen abre la ventana principal
     * @param onClose el usuario cerró la ventana pequeña con la ×
     */
    public MiniWindow(Runnable onOpen, Runnable onClose) {
        owner.initStyle(StageStyle.UTILITY);
        owner.setOpacity(0);
        owner.setWidth(1);
        owner.setHeight(1);
        owner.setX(-10000);
        owner.setY(-10000);
        stage.initOwner(owner);
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setTitle("Vivanet Pay");
        stage.setAlwaysOnTop(true);
        stage.setResizable(false);

        // encabezado: N de Nequi, nombre y estado con punto que late; × para cerrar
        Label letter = new Label("N");
        letter.getStyleClass().add("nequi-letter");
        StackPane tile = new StackPane(letter);
        tile.getStyleClass().add("nequi-tile");
        tile.setMinSize(36, 36);
        tile.setPrefSize(36, 36);
        tile.setMaxSize(36, 36);
        Label title = new Label("Nequi Negocios");
        title.getStyleClass().add("mini-title");
        Circle dot = new Circle(4);
        dot.getStyleClass().add("conn-dot");
        FadeTransition pulse = new FadeTransition(Duration.millis(900), dot);
        pulse.setFromValue(1);
        pulse.setToValue(0.25);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
        state.getStyleClass().add("conn-state");
        state.setGraphic(dot);
        state.setGraphicTextGap(6);
        VBox names = new VBox(1, title, state);
        Button close = new Button("✕");
        close.getStyleClass().add("mini-close");
        close.setAccessibleText("Cerrar la ventana pequeña");
        close.setTooltip(new Tooltip("Cerrar la ventana pequeña"));
        close.setOnAction(e -> {
            hide();
            onClose.run();
        });
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox head = new HBox(10, tile, names, gap, close);
        head.setAlignment(Pos.CENTER_LEFT);

        total.getStyleClass().add("mini-total");
        count.getStyleClass().add("muted");
        last.setWrapText(true);
        last.setMaxWidth(270);
        pending.getStyleClass().add("mini-pending");
        pending.managedProperty().bind(pending.textProperty().isNotEmpty());
        pending.visibleProperty().bind(pending.managedProperty());

        Button open = new Button("Abrir");
        open.getStyleClass().add("mini-open");
        open.setOnAction(e -> onOpen.run());
        open.setTooltip(new Tooltip("Abrir la ventana completa de Vivanet Pay"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(8, pending, spacer, open);
        bottom.setAlignment(Pos.CENTER_LEFT);

        VBox amount = new VBox(0, count, total);
        box.getChildren().setAll(head, amount, last, bottom);
        box.getStyleClass().add("mini-window");
        box.setPrefWidth(300);
        box.setMaxWidth(300);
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

        StackPane shell = new StackPane(box); // margen transparente para que se vea el brillo
        shell.getStyleClass().add("mini-shell");
        Scene scene = new Scene(shell);
        scene.setFill(Color.TRANSPARENT);
        Theme.apply(scene);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> onClose.run());
    }

    /** Estado de la conexión en el encabezado (verde = recibiendo, ámbar = revisar). */
    public void setStatus(ConnectionStatus st) {
        state.setText(st.title());
        box.getStyleClass().remove("problem");
        if (!st.ok()) {
            box.getStyleClass().add("problem");
        }
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    public void show() {
        if (!owner.isShowing()) {
            owner.show();
        }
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
        owner.hide();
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
