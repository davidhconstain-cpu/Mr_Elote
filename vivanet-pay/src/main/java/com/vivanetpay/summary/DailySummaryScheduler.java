package com.vivanetpay.summary;

import com.vivanetpay.domain.AppTime;
import com.vivanetpay.persistence.SettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Envío automático del resumen diario a la hora configurada (hora de Colombia). Si el computador estuvo apagado a
 * esa hora, se envía el del último día pendiente al volver a abrir (solo uno, no se acumulan). Tras un fallo se
 * reintenta cada {@link #RETRY}. {@link #tick()} se llama cada minuto desde un hilo de fondo.
 */
public final class DailySummaryScheduler {
    private static final Logger log = LoggerFactory.getLogger(DailySummaryScheduler.class);
    public static final String KEY_ENABLED = "summary.enabled";
    public static final String KEY_TO = "summary.to";
    public static final String KEY_TIME = "summary.time";
    public static final String KEY_LAST_SENT = "summary.lastSentDay";
    public static final String KEY_BUSINESS = "business.name";
    public static final LocalTime DEFAULT_TIME = LocalTime.of(21, 0);
    public static final Duration RETRY = Duration.ofMinutes(15);
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private final SettingsRepository settings;
    private final DailySummaryService summaries;
    private final Supplier<SummaryMailer> mailer;
    private final Clock clock;
    private Instant lastFailure;

    public DailySummaryScheduler(SettingsRepository settings, DailySummaryService summaries,
                                 Supplier<SummaryMailer> mailer, Clock clock) {
        this.settings = settings;
        this.summaries = summaries;
        this.mailer = mailer;
        this.clock = clock;
    }

    /** Configuración del envío. */
    public record Config(boolean enabled, List<String> to, LocalTime time, String businessName) {
        public Config {
            to = List.copyOf(to);
        }
    }

    /** Resultado de un intento. */
    public sealed interface Outcome {
        record Nothing() implements Outcome {
        }

        record Sent(LocalDate day, List<String> to) implements Outcome {
        }

        record NotAuthorized() implements Outcome {
        }

        record Failed(String message) implements Outcome {
        }
    }

    public Config config() {
        LocalTime time;
        try {
            time = settings.get(KEY_TIME).map(LocalTime::parse).orElse(DEFAULT_TIME);
        } catch (DateTimeParseException e) {
            time = DEFAULT_TIME;
        }
        return new Config(settings.get(KEY_ENABLED).map(Boolean::parseBoolean).orElse(false),
                parseEmails(settings.get(KEY_TO).orElse("")), time, settings.get(KEY_BUSINESS).orElse(""));
    }

    /**
     * Guarda la configuración. Al activarlo no se envían días viejos: el primer envío es el de hoy a la hora
     * indicada (o enseguida si esa hora ya pasó).
     *
     * @throws IllegalArgumentException si se activa sin correos válidos
     */
    public void save(boolean enabled, String to, LocalTime time, String businessName) {
        List<String> emails = parseEmails(to);
        if (enabled && emails.isEmpty()) {
            throw new IllegalArgumentException("Escribe al menos un correo válido para enviar el resumen.");
        }
        boolean wasEnabled = config().enabled();
        settings.put(KEY_TO, String.join(", ", emails));
        settings.put(KEY_TIME, (time == null ? DEFAULT_TIME : time).toString());
        settings.put(KEY_BUSINESS, businessName == null ? "" : businessName.strip());
        settings.put(KEY_ENABLED, Boolean.toString(enabled));
        if (enabled && !wasEnabled) {
            settings.put(KEY_LAST_SENT, AppTime.localDate(clock.instant()).minusDays(1).toString());
        }
    }

    /** Correos separados por coma, punto y coma o espacio. Máximo 3. Descarta los inválidos. */
    public static List<String> parseEmails(String text) {
        List<String> out = new ArrayList<>();
        for (String part : (text == null ? "" : text).split("[,;\\s]+")) {
            String e = part.strip();
            if (EMAIL.matcher(e).matches() && !out.contains(e) && out.size() < 3) {
                out.add(e);
            }
        }
        return out;
    }

    /** Día cuyo resumen ya debería haberse enviado a esta hora. */
    LocalDate dueDay(Instant now, LocalTime time) {
        ZonedDateTime local = AppTime.toLocal(now);
        return local.toLocalTime().isBefore(time) ? local.toLocalDate().minusDays(1) : local.toLocalDate();
    }

    public Optional<LocalDate> lastSentDay() {
        try {
            return settings.get(KEY_LAST_SENT).filter(s -> !s.isBlank()).map(LocalDate::parse);
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /** Envía si toca. Nunca lanza. */
    public synchronized Outcome tick() {
        try {
            Config cfg = config();
            if (!cfg.enabled() || cfg.to().isEmpty()) {
                return new Outcome.Nothing();
            }
            Instant now = clock.instant();
            LocalDate due = dueDay(now, cfg.time());
            if (lastSentDay().map(d -> !d.isBefore(due)).orElse(false)) {
                return new Outcome.Nothing();
            }
            if (lastFailure != null && now.isBefore(lastFailure.plus(RETRY))) {
                return new Outcome.Nothing();
            }
            Outcome o = send(due, cfg);
            lastFailure = o instanceof Outcome.Sent ? null : now;
            return o;
        } catch (RuntimeException e) {
            log.warn("No se pudo preparar el resumen diario: {}", e.getClass().getSimpleName());
            lastFailure = clock.instant();
            return new Outcome.Failed("No se pudo preparar el resumen diario.");
        }
    }

    /** Envía ya el resumen del día indicado (botón «Enviar ahora»). No cambia la programación. */
    public synchronized Outcome sendNow(LocalDate day) {
        Config cfg = config();
        if (cfg.to().isEmpty()) {
            return new Outcome.Failed("Escribe el correo al que se envía el resumen y guarda.");
        }
        return send(day, cfg);
    }

    private Outcome send(LocalDate day, Config cfg) {
        SummaryMailer m = mailer.get();
        if (m == null || !m.isAuthorized()) {
            return new Outcome.NotAuthorized();
        }
        DailySummary s = summaries.build(day);
        try {
            for (String to : cfg.to()) {
                m.send(to, s.subject(cfg.businessName()), s.text(cfg.businessName()));
            }
        } catch (IOException e) {
            log.warn("No se pudo enviar el resumen diario: {}", e.getClass().getSimpleName());
            return new Outcome.Failed("No se pudo enviar el resumen por correo (" + e.getMessage()
                    + "). Se reintentará en " + RETRY.toMinutes() + " minutos.");
        }
        LocalDate last = lastSentDay().orElse(LocalDate.MIN);
        if (day.isAfter(last)) {
            settings.put(KEY_LAST_SENT, day.toString());
        }
        log.info("Resumen diario del {} enviado a {} destinatario(s)", day, cfg.to().size());
        return new Outcome.Sent(day, cfg.to());
    }
}
