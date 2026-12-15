package com.vivanetpay.voice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Voces neuronales de Microsoft Azure (Speech, API REST de texto a voz). Necesita Internet, una región y una clave
 * del recurso de Azure; la clave se guarda en el almacén seguro y nunca se registra. Si falla, el anuncio se dice con
 * la voz de Windows ({@link PersonalitySpeechEngine}).
 */
public final class AzureSpeechEngine {
    private static final Logger log = LoggerFactory.getLogger(AzureSpeechEngine.class);
    /** Clave del almacén seguro donde se guarda la clave de Azure. */
    public static final String SECRET_KEY = "voice.azure.subscription";
    private static final Pattern REGION = Pattern.compile("[a-z0-9]{2,30}");
    private static final Pattern VOICE = Pattern.compile("[a-z]{2}-[A-Z]{2}-[A-Za-z]{2,40}Neural");
    private static final String OUTPUT_FORMAT = "riff-24khz-16bit-mono-pcm";

    /** Voz de Azure para la lista de la pantalla Voz. */
    public record CloudVoice(String id, String label) {
    }

    /** Voces recomendadas: Colombia primero. */
    public static final List<CloudVoice> VOICES = List.of(
            new CloudVoice("es-CO-SalomeNeural", "Salomé (Colombia, mujer)"),
            new CloudVoice("es-CO-GonzaloNeural", "Gonzalo (Colombia, hombre)"),
            new CloudVoice("es-MX-DaliaNeural", "Dalia (México, mujer)"),
            new CloudVoice("es-MX-JorgeNeural", "Jorge (México, hombre)"));

    private final HttpClient http;
    private volatile String region;
    private volatile String key;

    public AzureSpeechEngine() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());
    }

    AzureSpeechEngine(HttpClient http) {
        this.http = http;
    }

    /** Región (p. ej. {@code eastus}) y clave; null o vacíos = sin configurar. */
    public void configure(String region, char[] key) {
        String r = region == null ? null : region.strip().toLowerCase(java.util.Locale.ROOT);
        this.region = r != null && REGION.matcher(r).matches() ? r : null;
        this.key = key == null || key.length == 0 ? null : new String(key).strip();
    }

    public boolean isConfigured() {
        return region != null && key != null;
    }

    public static boolean isValidRegion(String region) {
        return region != null && REGION.matcher(region.strip().toLowerCase(java.util.Locale.ROOT)).matches();
    }

    static boolean isValidVoice(String voice) {
        return voice != null && VOICE.matcher(voice).matches();
    }

    /** Pide el audio a Azure. */
    byte[] synthesize(String text, String voice, int rate) throws SpeechEngine.SpeechException {
        String r = region;
        String k = key;
        if (r == null || k == null) {
            throw new SpeechEngine.SpeechException("La voz de Azure no está configurada");
        }
        if (!isValidVoice(voice)) {
            throw new SpeechEngine.SpeechException("Voz de Azure no válida");
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://" + r + ".tts.speech.microsoft.com/cognitiveservices/v1"))
                .timeout(Duration.ofSeconds(8))
                .header("Ocp-Apim-Subscription-Key", k)
                .header("Content-Type", "application/ssml+xml")
                .header("X-Microsoft-OutputFormat", OUTPUT_FORMAT)
                .header("User-Agent", "VivanetPay")
                .POST(HttpRequest.BodyPublishers.ofString(ssml(text, voice, rate), StandardCharsets.UTF_8))
                .build();
        HttpResponse<byte[]> resp;
        try {
            resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new SpeechEngine.SpeechException("Sin conexión con Azure (" + e.getClass().getSimpleName() + ")", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SpeechEngine.SpeechException("Voz de Azure interrumpida", e);
        }
        int status = resp.statusCode();
        if (status == 401 || status == 403) {
            throw new SpeechEngine.SpeechException("Azure rechazó la clave o la región (" + status + ")");
        }
        if (status == 429) {
            throw new SpeechEngine.SpeechException("Azure: se superó el límite de uso (429)");
        }
        if (status != 200 || resp.body() == null || resp.body().length < 100) {
            throw new SpeechEngine.SpeechException("Azure respondió " + status);
        }
        return resp.body();
    }

    /** Dice el texto con la voz de Azure (bloqueante). */
    void speak(String text, VoiceSettings s) throws SpeechEngine.SpeechException {
        byte[] wav = synthesize(text, s.cloudVoice(), s.rate());
        AudioPlayer.playWav(wav, s.volume());
        log.debug("Anuncio reproducido con voz de Azure");
    }

    /** SSML con el texto escapado (nunca se interpreta como marcado). */
    static String ssml(String text, String voice, int rate) {
        String lang = voice.substring(0, 5);
        int pct = Math.max(-10, Math.min(10, rate)) * 5;
        return "<speak version=\"1.0\" xmlns=\"http://www.w3.org/2001/10/synthesis\" xml:lang=\"" + lang + "\">"
                + "<voice name=\"" + voice + "\"><prosody rate=\"" + (pct >= 0 ? "+" : "") + pct + "%\">"
                + escape(text) + "</prosody></voice></speak>";
    }

    static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> {
                    if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
