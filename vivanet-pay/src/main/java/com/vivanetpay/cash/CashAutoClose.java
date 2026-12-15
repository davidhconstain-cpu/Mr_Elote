package com.vivanetpay.cash;

import com.vivanetpay.domain.AppTime;
import com.vivanetpay.persistence.SettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Cierre automático del turno de caja a una hora fija (por defecto 03:00, hora de Colombia). Si a esa hora queda un
 * turno abierto desde antes, se cierra con hora de cierre = la hora límite, sin valor registrado por el cajero
 * (no hay cuadre). Si el equipo estaba apagado, se cierra al volver a abrir Vivanet Pay, igual con la hora límite.
 */
public final class CashAutoClose {
    private static final Logger log = LoggerFactory.getLogger(CashAutoClose.class);
    public static final String KEY_ENABLED = "cash.autoClose.enabled";
    public static final String KEY_TIME = "cash.autoClose.time";
    public static final LocalTime DEFAULT_TIME = LocalTime.of(3, 0);
    public static final String ACTOR = "cierre-automatico";

    private final SettingsRepository settings;
    private final CashShiftService shifts;
    private final Clock clock;

    public CashAutoClose(SettingsRepository settings, CashShiftService shifts, Clock clock) {
        this.settings = settings;
        this.shifts = shifts;
        this.clock = clock;
    }

    public record Config(boolean enabled, LocalTime time) {
    }

    public Config config() {
        LocalTime time;
        try {
            time = settings.get(KEY_TIME).map(LocalTime::parse).orElse(DEFAULT_TIME);
        } catch (DateTimeParseException e) {
            time = DEFAULT_TIME;
        }
        return new Config(settings.get(KEY_ENABLED).map(Boolean::parseBoolean).orElse(true), time);
    }

    public void save(boolean enabled, LocalTime time) {
        settings.put(KEY_TIME, (time == null ? DEFAULT_TIME : time).toString());
        settings.put(KEY_ENABLED, Boolean.toString(enabled));
    }

    /** Última hora límite ya pasada (hoy a la hora configurada, o ayer si todavía no llega). */
    static Instant lastCutoff(Instant now, LocalTime time) {
        ZonedDateTime local = AppTime.toLocal(now);
        LocalDate day = local.toLocalDate();
        ZonedDateTime cutoff = day.atTime(time).atZone(AppTime.BOGOTA);
        if (cutoff.toInstant().isAfter(now)) {
            cutoff = day.minusDays(1).atTime(time).atZone(AppTime.BOGOTA);
        }
        return cutoff.toInstant();
    }

    /** Llamar cada minuto. @return el turno cerrado, si se cerró uno. */
    public synchronized Optional<CashShift> tick() {
        Config cfg = config();
        if (!cfg.enabled()) {
            return Optional.empty();
        }
        Optional<CashShift> open = shifts.current();
        if (open.isEmpty()) {
            return Optional.empty();
        }
        Instant cutoff = lastCutoff(clock.instant(), cfg.time());
        CashShift s = open.get();
        if (!s.openedAt().isBefore(cutoff)) {
            return Optional.empty();
        }
        try {
            CashShift closed = shifts.closeAt(s.id(), null, "Cierre automático a las "
                    + String.format("%02d:%02d", cfg.time().getHour(), cfg.time().getMinute()), ACTOR, cutoff);
            log.info("Turno de caja {} cerrado automáticamente", s.id());
            return Optional.of(closed);
        } catch (CashShiftService.ShiftException e) {
            return Optional.empty();
        }
    }
}
