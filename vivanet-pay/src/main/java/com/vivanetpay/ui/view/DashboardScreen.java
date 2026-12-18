package com.vivanetpay.ui.view;

import com.vivanetpay.reporting.DashboardSummary;
import com.vivanetpay.ui.Background;
import com.vivanetpay.ui.Ui;
import com.vivanetpay.ui.UiContext;
import com.vivanetpay.ui.viewmodel.DashboardModel;
import com.vivanetpay.ui.viewmodel.DashboardViewModel;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Tablero (RF-013): confirmado y por verificar siempre separados. */
public final class DashboardScreen implements Screen {
    private final UiContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final DashboardModel model = new DashboardModel();
    private final Label day = Ui.muted("");
    private final Label confirmedTotal = new Label();
    private final Label confirmedCount = Ui.muted("");
    private final Label unconfirmedTotal = new Label();
    private final Label unconfirmedCount = Ui.muted("");
    private final Label lastSync = Ui.text("");
    private final Label pending = Ui.text("");
    private final Button goPending = new Button("Ir a Pendientes");
    private final TableView<DashboardViewModel.BankLine> banks = Ui.table("Desglose por entidad", "Aún no hay movimientos hoy");
    private final TableView<DashboardViewModel.ConnectorLine> connectors = Ui.table("Estado de los conectores", "Sin conectores activos");

    public DashboardScreen(UiContext ctx) {
        this.ctx = ctx;
        confirmedTotal.getStyleClass().add("big-number");
        unconfirmedTotal.getStyleClass().add("big-number");
        goPending.setOnAction(e -> ctx.shell.navigate("pending"));
        banks.getColumns().add(Ui.col("Entidad", 200, DashboardViewModel.BankLine::bank));
        banks.getColumns().add(Ui.col("Confirmado", 230, DashboardViewModel.BankLine::confirmed));
        banks.getColumns().add(Ui.col("Por verificar", 230, DashboardViewModel.BankLine::unconfirmed));
        banks.setPrefHeight(200);
        connectors.getColumns().add(Ui.col("Conector", 160, DashboardViewModel.ConnectorLine::name));
        connectors.getColumns().add(Ui.col("Estado", 200, DashboardViewModel.ConnectorLine::status));
        connectors.getColumns().add(Ui.col("Detalle", 380, DashboardViewModel.ConnectorLine::detail));
        connectors.setPrefHeight(140);
        bindModel();

        VBox confirmed = Ui.card("card-ok", Ui.heading("✔ Confirmado hoy"), confirmedTotal, confirmedCount,
                Ui.muted("Confirmados automáticamente por fuente verificada o revisados por ti."));
        VBox unconfirmed = Ui.card("card-warn", Ui.heading("⚠ Por verificar hoy"), unconfirmedTotal, unconfirmedCount,
                Ui.muted("Posibles pagos: aún NO confirmados."));
        HBox cards = new HBox(14, confirmed, unconfirmed);
        HBox.setHgrow(confirmed, Priority.ALWAYS);
        HBox.setHgrow(unconfirmed, Priority.ALWAYS);
        confirmed.setMaxWidth(Double.MAX_VALUE);
        unconfirmed.setMaxWidth(Double.MAX_VALUE);

        Button mini = new Button("Ventana pequeña");
        mini.setOnAction(e -> ctx.shell.toggleMiniWindow());
        mini.setTooltip(new javafx.scene.control.Tooltip(
                "Muestra el total del día y el último pago en una ventanita en la esquina, siempre visible"));
        javafx.scene.layout.Region grow = new javafx.scene.layout.Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox titleBar = new HBox(10, Ui.title("Tablero"), grow, mini);
        titleBar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        recent.getColumns().add(Ui.col("Hora", 110, r -> hour(r.occurredAt())));
        recent.getColumns().add(Ui.col("Monto", 150, r -> com.vivanetpay.ui.Formats.money(r.amount())));
        recent.getColumns().add(Ui.col("Quién pagó", 280, r -> blank(r.sender()) ? "—" : r.sender().strip()));
        recent.getColumns().add(Ui.col("Entidad", 140, r -> blank(r.bank()) ? "—" : r.bank()));
        recent.setPrefHeight(300);
        Ui.named(recent, "Pagos confirmados de hoy, del más reciente al más antiguo");

        VBox content = new VBox(16, titleBar, day, connectionRow(), lastCard(), cards,
                new HBox(10, pending, goPending),
                Ui.heading("Pagos confirmados de hoy"), recent,
                Ui.heading("Desglose por entidad"), banks,
                Ui.heading("Conectores"), connectors,
                new HBox(6, Ui.heading("Última sincronización:"), lastSync));
        content.setPadding(new Insets(18));
        root.setContent(content);
        root.setFitToWidth(true);
    }

    /** Cuántos pagos confirmados de hoy se listan en el Tablero. */
    static final int RECENT_LIMIT = 30;
    private final TableView<com.vivanetpay.reporting.HistoryRow> recent =
            Ui.table("Pagos confirmados de hoy", "Aún no hay pagos confirmados hoy");
    private final Label lastAmount = new Label("—");
    private final Label lastWho = new Label("Sin movimientos hoy todavía");
    private final Label lastDetail = Ui.muted("Cuando llegue un pago aparecerá aquí al instante.");
    private final VBox lastBox = new VBox(6);

    /** Tarjeta grande con el último movimiento recibido (confirmado o por verificar). */
    private Node lastCard() {
        lastAmount.getStyleClass().add("big-number");
        lastAmount.getStyleClass().add("last-amount");
        lastWho.getStyleClass().add("last-who");
        lastWho.setWrapText(true);
        lastDetail.setWrapText(true);
        VBox who = new VBox(4, lastWho, lastDetail);
        HBox.setHgrow(who, Priority.ALWAYS);
        HBox row = new HBox(24, lastAmount, who);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        lastAmount.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        lastBox.getChildren().setAll(Ui.heading("Último movimiento recibido"), row);
        lastBox.getStyleClass().addAll("card", "card-last");
        lastBox.setPadding(new Insets(18, 24, 18, 24));
        lastBox.setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        return lastBox;
    }

    private void updateLast(com.vivanetpay.reporting.HistoryRow r) {
        lastBox.getStyleClass().remove("card-warn");
        if (r == null) {
            lastAmount.setText("—");
            lastWho.setText("Sin movimientos hoy todavía");
            lastDetail.setText("Cuando llegue un pago aparecerá aquí al instante.");
        } else {
            lastAmount.setText(com.vivanetpay.ui.Formats.money(r.amount()));
            lastWho.setText(blank(r.sender()) ? "Remitente no indicado" : r.sender().strip());
            lastDetail.setText(lastDetailText(r));
            if (!com.vivanetpay.domain.EventStatus.confirmedStatuses().contains(r.status())) {
                lastBox.getStyleClass().add("card-warn");
            }
        }
        lastBox.setAccessibleText("Último movimiento: " + lastAmount.getText() + ", " + lastWho.getText() + ". "
                + lastDetail.getText());
    }

    /** "Nequi · 10:30:12 · ✔ Confirmado y anunciado" (función pura). */
    static String lastDetailText(com.vivanetpay.reporting.HistoryRow r) {
        StringBuilder b = new StringBuilder();
        if (!blank(r.bank())) {
            b.append(r.bank()).append(" · ");
        }
        b.append(hour(r.occurredAt())).append(" · ").append(com.vivanetpay.ui.Formats.status(r.status()));
        return b.toString();
    }

    /** Solo la hora local (HH:mm:ss) de un instante. */
    static String hour(java.time.Instant t) {
        String s = com.vivanetpay.ui.Formats.time(t);
        int space = s.lastIndexOf(' ');
        return space > 0 ? s.substring(space + 1) : s;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private record Data(DashboardViewModel vm, com.vivanetpay.reporting.HistoryRow last,
                        java.util.List<com.vivanetpay.reporting.HistoryRow> recent) {
    }

    private final Label connState = new Label("Conectado");
    private final Label connDetail = Ui.muted("");
    private final HBox connRow = new HBox(18);

    /** Fila "Nequi Negocios · Conectado" con el estilo de tarjeta destacada. */
    private Node connectionRow() {
        Label letter = new Label("N");
        letter.getStyleClass().add("nequi-letter");
        javafx.scene.layout.StackPane tile = new javafx.scene.layout.StackPane(letter);
        tile.getStyleClass().add("nequi-tile");
        tile.setMinSize(52, 52);
        tile.setPrefSize(52, 52);
        tile.setMaxSize(52, 52);
        Label name = new Label("Nequi Negocios");
        name.getStyleClass().add("conn-name");
        VBox texts = new VBox(4, name, connDetail);
        HBox.setHgrow(texts, Priority.ALWAYS);
        javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(4.5);
        dot.getStyleClass().add("conn-dot");
        connState.getStyleClass().add("conn-state");
        connState.setGraphic(dot);
        connState.setGraphicTextGap(8);
        Button test = new Button("Ver conexión");
        test.setOnAction(e -> ctx.shell.navigate("connectors"));
        connState.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        test.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        texts.setMinWidth(0);
        connDetail.setWrapText(true);
        connRow.getChildren().setAll(tile, texts, connState, test);
        connRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        connRow.getStyleClass().addAll("card", "card-ok");
        connRow.setPadding(new Insets(20, 24, 20, 24));
        return connRow;
    }

    private void updateConnection(DashboardViewModel vm) {
        com.vivanetpay.ui.ConnectionStatus st = com.vivanetpay.ui.ConnectionStatus.of(ctx.connectorStates(),
                ctx.app.config().getInt("connector.gmail.pollSeconds", 20));
        connState.setText(st.title());
        connDetail.setText("Correo de Gmail · última revisión: " + vm.lastSyncText());
        connRow.getStyleClass().removeAll("card-ok", "card-warn", "problem");
        connRow.getStyleClass().addAll(st.ok() ? java.util.List.of("card-ok") : java.util.List.of("card-warn", "problem"));
    }

    @Override
    public String id() {
        return "dashboard";
    }

    @Override
    public String title() {
        return "Tablero";
    }

    @Override
    public Node node() {
        return root;
    }

    @Override
    public void refresh() {
        Background.run(() -> {
            DashboardSummary s = ctx.app.dashboardService().today();
            java.util.List<com.vivanetpay.reporting.HistoryRow> rows = ctx.app.historyService().search(
                    com.vivanetpay.reporting.HistoryFilter.builder().from(s.day()).to(s.day())
                            .statuses(com.vivanetpay.domain.EventStatus.confirmedStatuses()).limit(RECENT_LIMIT).build());
            return new Data(DashboardViewModel.of(s, ctx.connectorStates()), s.lastMovement(), rows);
        }, d -> {
            model.update(d.vm());
            updateConnection(d.vm());
            updateLast(d.last());
            recent.getItems().setAll(d.recent());
        }, e -> ctx.shell.banner("No se pudo cargar el tablero: " + Ui.describe(e)));
    }

    /** Los controles se enlazan una vez al modelo observable; refresh() solo entrega datos nuevos. */
    private void bindModel() {
        day.textProperty().bind(model.day());
        confirmedTotal.textProperty().bind(model.text(DashboardViewModel::confirmedTotal, ""));
        confirmedCount.textProperty().bind(model.text(DashboardViewModel::confirmedCount, ""));
        unconfirmedTotal.textProperty().bind(model.text(DashboardViewModel::unconfirmedTotal, ""));
        unconfirmedCount.textProperty().bind(model.text(DashboardViewModel::unconfirmedCount, ""));
        pending.textProperty().bind(model.text(DashboardViewModel::pendingText, ""));
        lastSync.textProperty().bind(model.text(DashboardViewModel::lastSyncText, ""));
        goPending.visibleProperty().bind(model.hasPending());
        goPending.managedProperty().bind(goPending.visibleProperty());
        banks.setItems(model.banks());
        connectors.setItems(model.connectors());
        // Lectores de pantalla: los importes grandes se leen con su significado, no como un número suelto.
        confirmedTotal.accessibleTextProperty().bind(model.text(vm -> "Confirmado hoy: " + vm.confirmedTotal()
                + ", " + vm.confirmedCount(), ""));
        unconfirmedTotal.accessibleTextProperty().bind(model.text(vm -> "Por verificar hoy, no confirmado: "
                + vm.unconfirmedTotal() + ", " + vm.unconfirmedCount(), ""));
    }
}
