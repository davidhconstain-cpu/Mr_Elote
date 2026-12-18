package com.vivanetpay.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

import java.util.Map;

/** Íconos de trazo (24×24) para la navegación y la marca; el color lo pone la hoja de estilos (clase "icon"). */
public final class Icons {
    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("dashboard", "M22 12h-4l-3 9L9 3l-3 9H2"),
            Map.entry("history", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0 M12 7v5l3 2"),
            Map.entry("pending", "M10.3 3.9L1.8 18a2 2 0 0 0 1.7 3h16.9a2 2 0 0 0 1.7 -3L13.7 3.9a2 2 0 0 0 -3.4 0z M12 9v4 M12 17h.01"),
            Map.entry("cash", "M19 7V5H5a2 2 0 0 0 0 4h16v10H5a2 2 0 0 1 -2 -2V7 M16 14h.01"),
            Map.entry("connectors", "M3 5h18v14H3z M3 7l9 6l9 -6"),
            Map.entry("voice", "M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1 -6 0z M5 10a7 7 0 0 0 14 0 M12 17v4"),
            Map.entry("settings", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M12 2v3 M12 19v3 M4.9 4.9l2.1 2.1 M17 17l2.1 2.1 M2 12h3 M19 12h3 M4.9 19.1l2.1 -2.1 M17 7l2.1 -2.1"),
            Map.entry("license", "M11 9a4 4 0 1 0 8 0a4 4 0 1 0 -8 0 M12.2 11.8L3 21 M6 18l2 2 M8.5 15.5l2 2"),
            Map.entry("diagnostics", "M9 3h6v4H9z M7 5H5v16h14V5h-2 M9 14l2 2l4 -4"),
            Map.entry("bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3 -2 3 -9 M10.3 21a1.94 1.94 0 0 0 3.4 0"));

    private Icons() {
    }

    /** Ícono por clave; una clave desconocida da un espacio vacío del mismo tamaño. */
    public static Node of(String key, double size) {
        Rectangle box = new Rectangle(24, 24);
        box.setFill(null); // fija la caja de 24×24 aunque el trazo sea más pequeño
        box.setStroke(null);
        Group g = new Group(box);
        String p = PATHS.get(key);
        if (p != null) {
            SVGPath path = new SVGPath();
            path.setContent(p);
            path.getStyleClass().add("icon");
            g.getChildren().add(path);
        }
        double scale = size / 24.0;
        g.setScaleX(scale);
        g.setScaleY(scale);
        return new Group(g);
    }

    static boolean has(String key) {
        return PATHS.containsKey(key);
    }
}
