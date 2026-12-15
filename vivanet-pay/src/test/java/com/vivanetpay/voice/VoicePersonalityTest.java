package com.vivanetpay.voice;

import com.vivanetpay.domain.AnnouncementKind;
import com.vivanetpay.domain.EventStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VoicePersonalityTest {

    private static AnnouncementRequest confirmed(long amount, String sender) {
        return new AnnouncementRequest(1L, 1L, AnnouncementKind.PAGO_CONFIRMADO, EventStatus.VALIDADO_POR_FUENTE,
                "Nequi", amount, sender, null, false, null, null);
    }

    private static AnnouncementRequest posible(long amount) {
        return new AnnouncementRequest(2L, 2L, AnnouncementKind.POSIBLE_PAGO, EventStatus.PARSEADO,
                "Nequi", amount, "ANA PEREZ", null, false, null, null);
    }

    private static VoiceSettings with(VoiceStyle style, boolean sender) {
        return new VoiceSettings(true, 80, 0, null, sender, style, true, null);
    }

    @Test
    void estiloAlegreVariaLasFrasesYUsaNombreYMonto() {
        VoiceSettings s = with(VoiceStyle.ALEGRE, true);
        Set<String> distintas = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            distintas.add(AnnouncementMessages.build(confirmed(40_000, "JUAN PEREZ"), s, i));
        }
        assertThat(distintas).hasSize(3).allSatisfy(t -> assertThat(t).containsIgnoringCase("cuarenta mil pesos")
                .contains("Juan Perez", "Nequi").doesNotContainPattern("[0-9]"));
        assertThat(AnnouncementMessages.build(confirmed(40_000, "JUAN PEREZ"), s, 0))
                .isEqualTo("¡Llegó plata! Cuarenta mil pesos de Juan Perez por Nequi.");
    }

    @Test
    void sinNombreNoQuedanHuecos() {
        for (VoiceStyle st : VoiceStyle.values()) {
            for (int i = 0; i < 3; i++) {
                String t = AnnouncementMessages.build(confirmed(52_000, null), with(st, false), i);
                assertThat(t).as(st + " " + i).containsIgnoringCase("cincuenta y dos mil pesos")
                        .doesNotContain("{", "  ", " de por");
            }
        }
    }

    @Test
    void ventaGrandeSeCelebraSoloConPersonalidad() {
        assertThat(AnnouncementMessages.build(confirmed(600_000, null), with(VoiceStyle.PAISA, false), 0))
                .startsWith("¡Ave María, qué ventica! ");
        assertThat(AnnouncementMessages.build(confirmed(600_000, null), with(VoiceStyle.FORMAL, false), 0))
                .isEqualTo("Pago recibido por seiscientos mil pesos desde Nequi.");
        assertThat(AnnouncementMessages.build(confirmed(499_999, null), with(VoiceStyle.PAISA, false), 0))
                .doesNotContain("Ave María");
    }

    @ParameterizedTest
    @EnumSource(VoiceStyle.class)
    void unPosiblePagoNuncaCelebraEnNingunEstilo(VoiceStyle st) {
        String t = AnnouncementMessages.build(posible(600_000), with(st, true), 0);
        assertThat(t).isEqualTo("Nueva notificación de Nequi por seiscientos mil pesos de Ana Perez. Verifica el pago.");
    }

    @Test
    void estiloGuardadoDesconocidoEsFormal() {
        assertThat(VoiceStyle.parse("costeno")).isEqualTo(VoiceStyle.COSTENO);
        assertThat(VoiceStyle.parse("??")).isEqualTo(VoiceStyle.FORMAL);
        assertThat(VoiceStyle.parse(null)).isEqualTo(VoiceStyle.FORMAL);
        assertThat(new VoiceSettings(true, 80, 0, null, true).style()).isEqualTo(VoiceStyle.FORMAL);
    }

    // ---------------------------------------------------------------- motor con sonido y Azure

    static final class Recorder implements SpeechEngine {
        final List<String> said = new ArrayList<>();

        @Override
        public String id() {
            return "local";
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public void speak(String text, VoiceSettings settings) {
            said.add("local:" + text);
        }
    }

    @Test
    void sonidoYVozDeAzureConRespaldoEnWindows() throws Exception {
        Recorder local = new Recorder();
        List<String> events = local.said;
        boolean[] azureFails = {false};
        PersonalitySpeechEngine.CloudSpeaker cloud = new PersonalitySpeechEngine.CloudSpeaker() {
            @Override
            public boolean isConfigured() {
                return true;
            }

            @Override
            public void speak(String text, VoiceSettings s) throws SpeechEngine.SpeechException {
                if (azureFails[0]) {
                    throw new SpeechEngine.SpeechException("Sin conexión con Azure");
                }
                events.add("azure:" + s.cloudVoice() + ":" + text);
            }
        };
        PersonalitySpeechEngine e = new PersonalitySpeechEngine(local, new AzureSpeechEngine(), cloud,
                v -> events.add("ding"));

        VoiceSettings s = new VoiceSettings(true, 80, 0, null, true, VoiceStyle.ALEGRE, true, "es-CO-SalomeNeural");
        e.speak("Hola", s);
        assertThat(events).containsExactly("ding", "azure:es-CO-SalomeNeural:Hola");

        events.clear();
        azureFails[0] = true;
        e.speak("Hola", s);
        assertThat(events).as("si Azure falla, se dice con Windows").containsExactly("ding", "local:Hola");
        assertThat(e.lastCloudError()).contains("Azure");

        events.clear();
        e.speak("Hola", s.withPersonality(VoiceStyle.ALEGRE, false, null));
        assertThat(events).containsExactly("local:Hola");
    }

    @Test
    void unSonidoQueFallaNoImpideLaVoz() throws Exception {
        Recorder local = new Recorder();
        PersonalitySpeechEngine e = new PersonalitySpeechEngine(local, new AzureSpeechEngine(),
                new PersonalitySpeechEngine.CloudSpeaker() {
                    @Override
                    public boolean isConfigured() {
                        return false;
                    }

                    @Override
                    public void speak(String text, VoiceSettings s) {
                        throw new AssertionError("no configurado");
                    }
                }, v -> {
                    throw new SpeechEngine.SpeechException("sin parlantes");
                });
        e.speak("Hola", new VoiceSettings(true, 80, 0, null, true, VoiceStyle.ALEGRE, true, "es-CO-GonzaloNeural"));
        assertThat(local.said).containsExactly("local:Hola");
    }

    @Test
    void ssmlEscapaElTextoYValidaVozYRegion() {
        String x = AzureSpeechEngine.ssml("Ana <b>&\"'</b>\u0007", "es-CO-SalomeNeural", 2);
        assertThat(x).contains("<voice name=\"es-CO-SalomeNeural\">", "xml:lang=\"es-CO\"", "rate=\"+10%\"",
                "Ana &lt;b&gt;&amp;&quot;&apos;&lt;/b&gt;").doesNotContain("\u0007", "<b>");
        assertThat(AzureSpeechEngine.isValidVoice("es-CO-SalomeNeural")).isTrue();
        assertThat(AzureSpeechEngine.isValidVoice("es-CO-Salome\"><x")).isFalse();
        assertThat(AzureSpeechEngine.isValidRegion("eastus")).isTrue();
        assertThat(AzureSpeechEngine.isValidRegion("evil.example/x")).isFalse();

        AzureSpeechEngine a = new AzureSpeechEngine();
        assertThat(a.isConfigured()).isFalse();
        a.configure("evil.example/x", "k".toCharArray());
        assertThat(a.isConfigured()).as("una región rara no arma otra URL").isFalse();
        assertThatThrownBy(() -> a.synthesize("hola", "es-CO-SalomeNeural", 0)).hasMessageContaining("no está configurada");
        a.configure("EastUS ", "abc".toCharArray());
        assertThat(a.isConfigured()).isTrue();
        a.configure("eastus", null);
        assertThat(a.isConfigured()).isFalse();
    }

    @Test
    void elSonidoDeCajaDuraMenosDeUnSegundo() {
        byte[] pcm = Chime.pcm();
        double seconds = pcm.length / 2.0 / Chime.RATE;
        assertThat(seconds).isBetween(0.5, 1.0);
    }
}
