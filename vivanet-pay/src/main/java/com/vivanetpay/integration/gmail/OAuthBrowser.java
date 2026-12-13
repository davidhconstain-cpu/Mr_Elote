package com.vivanetpay.integration.gmail;

import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Abre la página de autorización de Google. La librería de Google, si no logra abrir el navegador, solo escribe el
 * enlace en la consola (que el usuario nunca ve). Aquí: 1) se avisa a la interfaz con el enlace, para que lo muestre
 * con un botón «Copiar»; 2) se intenta {@link Desktop#browse}; 3) en Windows, si falla, se usa
 * {@code rundll32 url.dll,FileProtocolHandler}. Solo se abren direcciones https de Google.
 */
public final class OAuthBrowser implements AuthorizationCodeInstalledApp.Browser {

    private static final Logger log = LoggerFactory.getLogger(OAuthBrowser.class);
    private static volatile Consumer<String> linkListener;

    /** La interfaz registra aquí quién muestra el enlace de autorización (puede ser null). */
    public static void setLinkListener(Consumer<String> listener) {
        linkListener = listener;
    }

    @Override
    public void browse(String url) {
        if (!isGoogleAuthUrl(url)) {
            log.warn("Se ignoró una dirección de autorización que no es de Google");
            return;
        }
        Consumer<String> l = linkListener;
        if (l != null) {
            try {
                l.accept(url);
            } catch (RuntimeException e) {
                log.warn("No se pudo mostrar el enlace de autorización: {}", e.getClass().getSimpleName());
            }
        }
        if (open(url)) {
            return;
        }
        log.warn("No se pudo abrir el navegador para autorizar Gmail; el usuario debe copiar el enlace");
    }

    static boolean isGoogleAuthUrl(String url) {
        if (url == null) {
            return false;
        }
        try {
            URI u = URI.create(url);
            return "https".equalsIgnoreCase(u.getScheme()) && "accounts.google.com".equalsIgnoreCase(u.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Intenta abrir el navegador predeterminado; true si alguno de los métodos funcionó. */
    public static boolean open(String url) {
        if (!isGoogleAuthUrl(url)) {
            return false;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return true;
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Desktop.browse falló: {}", e.getClass().getSimpleName());
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            try {
                new ProcessBuilder(List.of("rundll32", "url.dll,FileProtocolHandler", url)).start();
                return true;
            } catch (IOException | RuntimeException e) {
                log.warn("rundll32 no pudo abrir el navegador: {}", e.getClass().getSimpleName());
            }
        }
        return false;
    }
}
