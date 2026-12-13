package com.vivanetpay.integration.gmail;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthBrowserTest {

    @Test
    void soloAceptaEnlacesHttpsDeCuentasDeGoogle() {
        assertThat(OAuthBrowser.isGoogleAuthUrl("https://accounts.google.com/o/oauth2/auth?client_id=x")).isTrue();
        assertThat(OAuthBrowser.isGoogleAuthUrl("http://accounts.google.com/o/oauth2/auth")).isFalse();
        assertThat(OAuthBrowser.isGoogleAuthUrl("https://accounts.google.com.evil.example/x")).isFalse();
        assertThat(OAuthBrowser.isGoogleAuthUrl("file:///C:/Windows/system32/calc.exe")).isFalse();
        assertThat(OAuthBrowser.isGoogleAuthUrl(null)).isFalse();
        assertThat(OAuthBrowser.isGoogleAuthUrl("no es una url")).isFalse();
    }

    @Test
    void avisaALaInterfazConElEnlaceAunqueNoHayaNavegador() {
        List<String> shown = new ArrayList<>();
        OAuthBrowser.setLinkListener(shown::add);
        try {
            String url = "https://accounts.google.com/o/oauth2/auth?client_id=x";
            System.setProperty("java.awt.headless", "true");
            new OAuthBrowser().browse(url);
            new OAuthBrowser().browse("https://malicioso.example/x");
            assertThat(shown).containsExactly(url);
        } finally {
            OAuthBrowser.setLinkListener(null);
        }
    }
}
