package com.vivanetpay.ui;

import com.vivanetpay.ui.view.CashScreen;
import com.vivanetpay.ui.view.ConnectorsScreen;
import com.vivanetpay.ui.view.DashboardScreen;
import com.vivanetpay.ui.view.DiagnosticsScreen;
import com.vivanetpay.ui.view.LicenseScreen;
import com.vivanetpay.ui.view.HistoryScreen;
import com.vivanetpay.ui.view.PendingScreen;
import com.vivanetpay.ui.view.Screen;
import com.vivanetpay.ui.view.SettingsScreen;
import com.vivanetpay.ui.view.VoiceScreen;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;

/** Contenedor con navegación lateral y barra de avisos. */
public final class MainWindow {
    private final BorderPane root = new BorderPane();
    private final StackPane center = new StackPane();
    private final Map<String, Screen> screens = new LinkedHashMap<>();
    private final Map<String, ToggleButton> buttons = new LinkedHashMap<>();
    private final ToggleGroup group = new ToggleGroup();
    private final Label banner = new Label();
    private final HBox bannerBar = new HBox(10);
    private String currentId;

    public MainWindow(UiContext ctx) {
        for (Screen s : new Screen[]{new DashboardScreen(ctx), new HistoryScreen(ctx), new PendingScreen(ctx), new CashScreen(ctx),
                new ConnectorsScreen(ctx), new VoiceScreen(ctx), new SettingsScreen(ctx), new LicenseScreen(ctx), new DiagnosticsScreen(ctx)}) {
            screens.put(s.id(), s);
        }
        VBox nav = new VBox(6);
        nav.getStyleClass().add("nav");
        nav.setPrefWidth(236);
        nav.setMinWidth(236);
        nav.getChildren().add(brand());
        int n = 0;
        for (Screen s : screens.values()) {
            n++;
            ToggleButton b = new ToggleButton(s.title(), Icons.of(s.id(), 20));
            b.getStyleClass().setAll("nav-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setToggleGroup(group);
            b.setOnAction(e -> show(s.id()));
            b.setAccessibleText("Pantalla " + s.title());
            b.setAccessibleHelp("Atajo Ctrl+" + n);
            b.setTooltip(new Tooltip(s.title() + " (Ctrl+" + n + ")"));
            buttons.put(s.id(), b);
            nav.getChildren().add(b);
        }
        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);
        nav.getChildren().addAll(push, statusCard());
        nav.setAccessibleText("Navegación principal");
        // evita des-seleccionar al pulsar de nuevo el botón activo
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null && old != null) {
                group.selectToggle(old);
            }
        });
        banner.getStyleClass().add("banner");
        banner.setWrapText(true);
        banner.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(banner, Priority.ALWAYS);
        // Cerrable con ratón o teclado (antes solo con clic sobre el texto)
        Button close = new Button("Cerrar aviso");
        close.getStyleClass().add("banner-close");
        close.setOnAction(e -> hideBanner());
        bannerBar.getStyleClass().add("banner-bar");
        bannerBar.getChildren().addAll(banner, close);
        bannerBar.setAccessibleRole(AccessibleRole.TEXT);
        bannerBar.setVisible(false);
        bannerBar.setManaged(false);
        root.setLeft(nav);
        root.setCenter(center);
        root.setTop(bannerBar);
        root.sceneProperty().addListener((o, old, scene) -> {
            if (scene != null) {
                installShortcuts(scene);
            }
        });
        show("dashboard");
    }

    private final Label businessName = new Label("Avisos de pagos Nequi");
    private final Label statusTitle = new Label("Iniciando…");
    private final Label statusDetail = new Label("");
    private final VBox statusBox = new VBox(6);

    /** Logo verde con campana, nombre de la app y del negocio. */
    private Node brand() {
        StackPane logo = new StackPane(Icons.of("bell", 24));
        logo.getStyleClass().add("brand-logo");
        logo.setMinSize(44, 44);
        logo.setPrefSize(44, 44);
        logo.setMaxSize(44, 44);
        Label name = new Label("Vivanet Pay");
        name.getStyleClass().add("nav-title");
        businessName.getStyleClass().add("brand-sub");
        businessName.setWrapText(true);
        VBox texts = new VBox(2, name, businessName);
        HBox brand = new HBox(12, logo, texts);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("brand");
        return brand;
    }

    /** Tarjeta inferior de la barra lateral con el estado de la conexión. */
    private Node statusCard() {
        Circle dot = new Circle(4);
        dot.getStyleClass().add("status-dot");
        FadeTransition pulse = new FadeTransition(Duration.millis(900), dot);
        pulse.setFromValue(1);
        pulse.setToValue(0.25);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
        statusTitle.getStyleClass().add("status-title");
        statusTitle.setWrapText(true);
        statusTitle.setGraphic(dot);
        statusTitle.setGraphicTextGap(8);
        statusDetail.getStyleClass().add("status-detail");
        statusDetail.setWrapText(true);
        statusBox.getChildren().setAll(statusTitle, statusDetail);
        statusBox.getStyleClass().add("status-card");
        statusBox.setAccessibleRole(AccessibleRole.TEXT);
        return statusBox;
    }

    /** Nombre del negocio bajo el logo (vacío = texto genérico). */
    public void setBusinessName(String name) {
        businessName.setText(name == null || name.isBlank() ? "Avisos de pagos Nequi" : name.strip());
    }

    /** Estado de la conexión en la tarjeta inferior de la barra lateral. */
    public void setStatus(ConnectionStatus st) {
        statusTitle.setText(st.title());
        statusDetail.setText(st.detail());
        statusBox.getStyleClass().remove("problem");
        if (!st.ok()) {
            statusBox.getStyleClass().add("problem");
        }
        statusBox.setAccessibleText("Conexión: " + st.title() + ". " + st.detail());
    }

    /** Ctrl+1..7 abren cada pantalla en el orden de la navegación. */
    private void installShortcuts(Scene scene) {
        int n = 0;
        for (String id : screens.keySet()) {
            n++;
            KeyCode code = KeyCode.getKeyCode(Integer.toString(n));
            if (code != null) {
                scene.getAccelerators().put(new KeyCodeCombination(code, KeyCombination.SHORTCUT_DOWN), () -> show(id));
            }
        }
    }

    public Parent root() {
        return root;
    }

    public void show(String id) {
        Screen s = screens.get(id);
        if (s == null) {
            return;
        }
        currentId = id;
        center.getChildren().setAll(s.node());
        ToggleButton selected = buttons.get(id);
        selected.setSelected(true);
        // Si el foco quedó en otro botón del menú (p. ej. al navegar por atajo o desde un botón), lo movemos al
        // activo: el contorno de foco no debe señalar una pantalla que no es la actual.
        Scene scene = root.getScene();
        if (scene != null && buttons.containsValue(scene.getFocusOwner()) && scene.getFocusOwner() != selected) {
            selected.requestFocus();
        }
        s.refresh();
    }

    /** Refresca la pantalla visible (llamado por eventos del bus). */
    public void refreshCurrent() {
        if (currentId != null) {
            screens.get(currentId).refresh();
        }
    }

    /** Clave del aviso visible (p. ej. "conector:GMAIL") para poder quitarlo cuando el problema se resuelve. */
    private String bannerKey;

    public void banner(String message) {
        banner(null, message);
    }

    /** Muestra un aviso asociado a una clave; {@link #clearBanner(String)} lo quita solo si sigue siendo ese. */
    public void banner(String key, String message) {
        bannerKey = key;
        banner.setText("⚠ " + message);
        bannerBar.setAccessibleText("Aviso: " + message);
        bannerBar.setVisible(true);
        bannerBar.setManaged(true);
    }

    /** Quita el aviso si el visible corresponde a esa clave (no borra avisos más recientes de otro origen). */
    public void clearBanner(String key) {
        if (key != null && key.equals(bannerKey)) {
            hideBanner();
        }
    }

    private void hideBanner() {
        bannerKey = null;
        bannerBar.setVisible(false);
        bannerBar.setManaged(false);
    }
}
