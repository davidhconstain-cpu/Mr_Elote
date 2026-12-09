package com.vivanetpay.licensing;

import com.vivanetpay.domain.Actors;
import com.vivanetpay.domain.AppTime;
import com.vivanetpay.domain.AuditEntry;
import com.vivanetpay.persistence.AuditRepository;
import com.vivanetpay.persistence.Database;
import com.vivanetpay.persistence.LicenseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.PublicKey;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Licenciamiento local (DP-07): prueba gratuita de un mes y activación con código firmado (Ed25519).
 * <ul>
 *   <li>La prueba empieza en la primera ejecución y dura {@link #TRIAL_DURATION}.</li>
 *   <li>Un código válido para el código de equipo de esta instalación activa la licencia hasta su fecha de
 *       vencimiento, con {@link #GRACE} de gracia para renovar.</li>
 *   <li>Si el reloj retrocede más de {@link #CLOCK_TOLERANCE} respecto al máximo observado, el estado pasa a
 *       {@link LicenseStatus#SOSPECHOSO} (R-09) hasta que se active un código válido. Los vencimientos se miden
 *       con el máximo instante observado, así retroceder el reloj no alarga la prueba ni la licencia.</li>
 * </ul>
 * Los códigos guardados se vuelven a verificar con la clave pública en cada chequeo: editar la base no extiende
 * la licencia.
 */
public final class LicenseService {
    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);
    public static final String LOCAL_TRIAL_ID = "LOCAL-TRIAL";
    /** Prueba gratuita: un mes. */
    public static final Duration TRIAL_DURATION = Duration.ofDays(30);
    /** Días de gracia después del vencimiento de la licencia pagada. */
    public static final Duration GRACE = Duration.ofDays(3);
    /** Tolerancia de ajustes de reloj (NTP, cambio manual menor) antes de considerar sospechoso. */
    public static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(10);
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
    private static final long DAY_MS = Duration.ofDays(1).toMillis();

    private final Database db;
    private final LicenseRepository repo;
    private final AuditRepository audit;
    private final Clock clock;
    private final PublicKey publicKey;
    private final SecureRandom random = new SecureRandom();

    public LicenseService(Database db, LicenseRepository repo, AuditRepository audit, Clock clock) {
        this(db, repo, audit, clock, LicenseCode.officialPublicKey());
    }

    public LicenseService(Database db, LicenseRepository repo, AuditRepository audit, Clock clock,
                          PublicKey publicKey) {
        this.db = db;
        this.repo = repo;
        this.audit = audit;
        this.clock = clock;
        this.publicKey = publicKey;
    }

    /** Resultado de {@link #activate(String)}. */
    public sealed interface ActivationResult {
        record Activated(LicenseInfo info) implements ActivationResult {
        }

        record Rejected(String reason) implements ActivationResult {
        }
    }

    /** Verifica y actualiza el estado local. Inicia la prueba en la primera ejecución. */
    public LicenseInfo check() {
        Instant now = clock.instant();
        return db.inTransaction(c -> evaluate(c, now, false));
    }

    /** Código de equipo de esta instalación (lo crea si no existe). */
    public String equipmentCode() {
        Instant now = clock.instant();
        return db.inTransaction(c -> ensureInstallId(c, now));
    }

    /** Valida y guarda un código de activación. No lanza por códigos inválidos: devuelve el motivo. */
    public ActivationResult activate(String code) {
        Instant now = clock.instant();
        LicenseCode parsed;
        try {
            parsed = LicenseCode.parse(code, publicKey);
        } catch (LicenseCode.InvalidCodeException e) {
            return new ActivationResult.Rejected(e.getMessage());
        }
        return db.inTransaction(c -> {
            String equipment = ensureInstallId(c, now);
            if (!parsed.matchesEquipment(equipment)) {
                return new ActivationResult.Rejected("Este código es para otro equipo (" + parsed.equipment()
                        + "). El código de este equipo es " + equipment + ": envíaselo al proveedor.");
            }
            Instant expiresAt = expiresAt(parsed.expires());
            if (!now.isBefore(expiresAt.plus(GRACE))) {
                return new ActivationResult.Rejected("Este código venció el " + day(parsed.expires())
                        + ". Pide al proveedor un código de renovación.");
            }
            repo.saveActivation(c, new LicenseRepository.Activation(parsed.id(), parsed.customer(), parsed.plan(),
                    parsed.equipment(), expiresAt, now, parsed.rawCode()));
            audit.insert(c, new AuditEntry(null, AuditEntry.ENTITY_LICENSE, parsed.id(), AuditEntry.ACTION_CREATE,
                    null, LicenseStatus.ACTIVA.name(), Actors.LICENSING, "Activación plan " + parsed.plan()
                    + " hasta " + day(parsed.expires()) + " para «" + parsed.customer() + "»", null, now));
            log.info("Licencia {} activada (plan {}, vence {})", parsed.id(), parsed.plan(), parsed.expires());
            return new ActivationResult.Activated(evaluate(c, now, true));
        });
    }

    private LicenseInfo evaluate(Connection c, Instant now, boolean trustClock) throws SQLException {
        String equipment = ensureInstallId(c, now);
        var existing = repo.find(c, LOCAL_TRIAL_ID);
        LicenseRepository.Row r;
        LicenseStatus previous;
        if (existing.isEmpty()) {
            r = new LicenseRepository.Row(LOCAL_TRIAL_ID, LicenseStatus.PRUEBA_ACTIVA.name(), now,
                    now.plus(TRIAL_DURATION), now, now, now);
            repo.upsert(c, r);
            audit.insert(c, new AuditEntry(null, AuditEntry.ENTITY_LICENSE, LOCAL_TRIAL_ID, AuditEntry.ACTION_CREATE,
                    null, r.status(), Actors.LICENSING, "Inicio de la prueba gratuita de 30 días", null, now));
            previous = LicenseStatus.PRUEBA_ACTIVA;
        } else {
            r = existing.get();
            previous = LicenseStatus.valueOf(r.status());
        }
        // Instalaciones con la prueba anterior de 14 días pasan a un mes desde su inicio.
        Instant trialEnds = r.trialStartedAt().plus(TRIAL_DURATION);
        if (r.trialEndsAt().isAfter(trialEnds)) {
            trialEnds = r.trialEndsAt();
        }
        boolean rolledBack = now.isBefore(r.maxSeenAt().minus(CLOCK_TOLERANCE));
        Instant maxSeen = trustClock ? now : (r.maxSeenAt().isAfter(now) ? r.maxSeenAt() : now);
        Instant reference = maxSeen;
        Optional<LicenseCode> license = bestLicense(c, equipment);

        LicenseStatus next;
        Instant endsAt;
        if (!trustClock && (previous == LicenseStatus.SOSPECHOSO || rolledBack)) {
            next = LicenseStatus.SOSPECHOSO;
            endsAt = license.map(l -> expiresAt(l.expires())).orElse(trialEnds);
        } else if (license.isPresent()) {
            endsAt = expiresAt(license.get().expires());
            next = reference.isBefore(endsAt.plus(GRACE)) ? LicenseStatus.ACTIVA : LicenseStatus.LICENCIA_VENCIDA;
        } else {
            endsAt = trialEnds;
            next = reference.isBefore(trialEnds) ? LicenseStatus.PRUEBA_ACTIVA : LicenseStatus.PRUEBA_VENCIDA;
        }
        var updated = new LicenseRepository.Row(r.licenseId(), next.name(), r.trialStartedAt(), trialEnds, now,
                maxSeen, now);
        repo.upsert(c, updated);
        if (next != previous) {
            String reason = next == LicenseStatus.SOSPECHOSO
                    ? "Reloj del equipo retrocedido: ahora=" + now + ", máximo observado=" + r.maxSeenAt()
                    : null;
            audit.insert(c, new AuditEntry(null, AuditEntry.ENTITY_LICENSE, LOCAL_TRIAL_ID,
                    AuditEntry.ACTION_STATUS_CHANGE, previous.name(), next.name(), Actors.LICENSING, reason, null, now));
            if (next == LicenseStatus.SOSPECHOSO) {
                log.warn("Licencia marcada SOSPECHOSO por reloj retrocedido");
            } else {
                log.info("Estado de licencia: {} -> {}", previous, next);
            }
        }
        return toInfo(updated, next, endsAt, reference, equipment, license.orElse(null));
    }

    /** La licencia válida (firma correcta, de este equipo) que vence más tarde. */
    private Optional<LicenseCode> bestLicense(Connection c, String equipment) throws SQLException {
        LicenseCode best = null;
        for (LicenseRepository.Activation a : repo.activations(c)) {
            try {
                LicenseCode code = LicenseCode.parse(a.code(), publicKey);
                if (code.matchesEquipment(equipment) && (best == null || code.expires().isAfter(best.expires()))) {
                    best = code;
                }
            } catch (LicenseCode.InvalidCodeException e) {
                log.warn("Activación {} ignorada: {}", a.licenseId(), e.getMessage());
            }
        }
        return Optional.ofNullable(best);
    }

    private String ensureInstallId(Connection c, Instant now) throws SQLException {
        Optional<String> id = repo.installId(c);
        if (id.isPresent()) {
            return id.get();
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            if (i == 5) {
                sb.append('-');
            }
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        repo.saveInstallId(c, sb.toString(), now);
        return repo.installId(c).orElseThrow();
    }

    private static final java.time.format.DateTimeFormatter DAY =
            java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    static String day(LocalDate d) {
        return DAY.format(d);
    }

    /** El último día de vigencia es inclusivo en hora de Colombia. */
    static Instant expiresAt(LocalDate lastDay) {
        return lastDay.plusDays(1).atStartOfDay(AppTime.BOGOTA).toInstant();
    }

    private static LicenseInfo toInfo(LicenseRepository.Row r, LicenseStatus status, Instant endsAt, Instant reference,
                                      String equipment, LicenseCode license) {
        long remainingMs = Math.max(0, endsAt.toEpochMilli() - reference.toEpochMilli());
        long days = (remainingMs + DAY_MS - 1) / DAY_MS;
        if (!status.allowsCapture() && status != LicenseStatus.SOSPECHOSO) {
            days = 0;
        }
        String until = AppTime.format(endsAt.minusMillis(1)).substring(0, 10);
        String message = switch (status) {
            case PRUEBA_ACTIVA -> "Prueba gratuita activa: quedan " + days + " día(s), hasta el " + until
                    + ". Para seguir usando Vivanet Pay después, activa una licencia en la pantalla Licencia.";
            case PRUEBA_VENCIDA -> "La prueba gratuita terminó y la captura de pagos está detenida. Envía al "
                    + "proveedor el código de equipo " + equipment + " y pega el código de activación en Licencia.";
            case SOSPECHOSO -> "La fecha del equipo parece haber retrocedido. Corrige la fecha y hora de Windows "
                    + "y vuelve a pegar tu código de activación en Licencia (o contacta soporte).";
            case ACTIVA -> remainingMs > 0
                    ? "Licencia " + LicenseCode.planLabel(license.plan()).orElse(license.plan()).toLowerCase(java.util.Locale.ROOT)
                            + " activa hasta el " + day(license.expires()) + " (" + days + " día(s))."
                    : "Tu licencia venció el " + day(license.expires()) + ". Tienes unos días de gracia: pide la renovación "
                            + "al proveedor y pega el código nuevo en Licencia.";
            case LICENCIA_VENCIDA -> "Tu licencia venció el " + day(license.expires()) + " y la captura de pagos está "
                    + "detenida. Pide la renovación al proveedor (código de equipo " + equipment
                    + ") y pega el código nuevo en Licencia.";
        };
        return new LicenseInfo(status, r.trialStartedAt(), r.trialEndsAt(), r.lastCheckAt(), days, message, equipment,
                license == null ? null : license.customer(), license == null ? null : license.plan(),
                license == null ? null : endsAt);
    }
}
