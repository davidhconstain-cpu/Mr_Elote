package com.vivanetpay.cash;

import com.vivanetpay.domain.AppTime;
import com.vivanetpay.domain.AuditEntry;
import com.vivanetpay.domain.CopAmount;
import com.vivanetpay.persistence.AuditRepository;
import com.vivanetpay.persistence.CashShiftRepository;
import com.vivanetpay.persistence.Database;
import com.vivanetpay.persistence.ReportingQueries;
import com.vivanetpay.reporting.BankBreakdown;
import com.vivanetpay.reporting.PeriodTotals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Cierre de caja por turnos: un turno abierto a la vez; al cerrarlo se calculan y congelan las transferencias del
 * periodo [apertura, cierre) por fecha del movimiento, y se compara con lo que el cajero registró (opcional).
 * Accede a la base: llamar fuera del hilo de UI.
 */
public final class CashShiftService {
    /** Largo máximo del nombre del cajero y de la observación. */
    public static final int MAX_NAME = 40;
    public static final int MAX_NOTE = 200;

    private final Database db;
    private final CashShiftRepository repo;
    private final ReportingQueries queries;
    private final AuditRepository audit;
    private final Clock clock;

    public CashShiftService(Database db, CashShiftRepository repo, ReportingQueries queries, AuditRepository audit,
                            Clock clock) {
        this.db = db;
        this.repo = repo;
        this.queries = queries;
        this.audit = audit;
        this.clock = clock;
    }

    /** Turno abierto con sus totales hasta ahora. */
    public record LiveShift(CashShift shift, PeriodTotals totals, Instant asOf) {
    }

    /** Error de uso con mensaje para el usuario. */
    public static final class ShiftException extends RuntimeException {
        public ShiftException(String message) {
            super(message);
        }
    }

    public Optional<CashShift> current() {
        return db.withConnection(repo::findOpen);
    }

    public Optional<LiveShift> live() {
        Instant now = clock.instant();
        return current().map(s -> new LiveShift(s, queries.totals(s.openedAt(), now), now));
    }

    public CashShift open(String cashier, String actor) {
        String name = clean(cashier, MAX_NAME);
        if (name == null) {
            throw new ShiftException("Escribe el nombre de quien atiende la caja.");
        }
        Instant now = clock.instant();
        return db.inTransaction(c -> {
            Optional<CashShift> open = repo.findOpen(c);
            if (open.isPresent()) {
                throw new ShiftException("Ya hay un turno abierto de " + open.get().cashier()
                        + ". Ciérralo antes de abrir otro.");
            }
            long id = repo.insertOpen(c, name, now, actor);
            audit.insert(c, new AuditEntry(null, AuditEntry.ENTITY_CASH_SHIFT, String.valueOf(id),
                    AuditEntry.ACTION_CREATE, null, "ABIERTO", actor, "Apertura de turno de " + name, null, now));
            return repo.find(c, id).orElseThrow();
        });
    }

    /**
     * Cierra el turno.
     *
     * @param declaredTotal lo que el cajero registró en transferencias (null si no lo indica)
     */
    public CashShift close(long shiftId, Long declaredTotal, String note, String actor) {
        return closeAt(shiftId, declaredTotal, note, actor, clock.instant());
    }

    /**
     * Cierra el turno con hora de cierre {@code now} (el cierre automático usa la hora límite, aunque el equipo
     * estuviera apagado y se cierre después). Los totales se calculan sobre [apertura, now).
     */
    CashShift closeAt(long shiftId, Long declaredTotal, String note, String actor, Instant now) {
        if (declaredTotal != null && (declaredTotal < 0 || declaredTotal > CopAmount.MAX_REASONABLE)) {
            throw new ShiftException("El valor registrado no es válido.");
        }
        return db.inTransaction(c -> {
            CashShift s = repo.find(c, shiftId).orElseThrow(() -> new ShiftException("El turno ya no existe."));
            if (!s.isOpen()) {
                throw new ShiftException("Este turno ya estaba cerrado.");
            }
            PeriodTotals t = queries.totals(s.openedAt(), now);
            repo.close(c, shiftId, now, actor, declaredTotal, t, clean(note, MAX_NOTE));
            CashShift closed = repo.find(c, shiftId).orElseThrow();
            audit.insert(c, new AuditEntry(null, AuditEntry.ENTITY_CASH_SHIFT, String.valueOf(shiftId),
                    AuditEntry.ACTION_CLOSE, "ABIERTO", "CERRADO", actor, "Cierre: " + t.confirmedCount()
                    + " confirmados por " + CopAmount.format(t.confirmedTotal())
                    + (closed.difference() == null ? "" : "; diferencia " + CopAmount.format(closed.difference())),
                    null, now));
            return closed;
        });
    }

    public List<CashShift> recentClosed(int limit) {
        return db.withConnection(c -> repo.recentClosed(c, limit));
    }

    /** Turnos cerrados durante el día local {@code day}. */
    public List<CashShift> closedOn(LocalDate day) {
        return db.withConnection(c -> repo.closedBetween(c, AppTime.startOfDay(day), AppTime.endOfDay(day)));
    }

    /** Texto del cierre para copiar a WhatsApp o imprimir. */
    public static String summaryText(CashShift s, String businessName) {
        StringBuilder sb = new StringBuilder();
        sb.append("CIERRE DE CAJA");
        if (businessName != null && !businessName.isBlank()) {
            sb.append(" — ").append(businessName.strip());
        }
        sb.append('\n').append("Cajero: ").append(s.cashier()).append('\n');
        sb.append("Turno: ").append(AppTime.format(s.openedAt())).append(" a ")
                .append(s.closedAt() == null ? "(abierto)" : AppTime.format(s.closedAt())).append('\n');
        sb.append('\n');
        sb.append("Transferencias confirmadas: ").append(n(s.confirmedCount())).append(" por ")
                .append(CopAmount.format(z(s.confirmedTotal()))).append('\n');
        if (n(s.unconfirmedCount()) > 0) {
            sb.append("Por verificar (no sumadas): ").append(n(s.unconfirmedCount())).append(" por ")
                    .append(CopAmount.format(z(s.unconfirmedTotal()))).append('\n');
        }
        if (s.declaredTotal() != null) {
            sb.append("Registrado por el cajero: ").append(CopAmount.format(s.declaredTotal())).append('\n');
            long d = s.difference();
            sb.append(d == 0 ? "Cuadre: OK, sin diferencia"
                    : d > 0 ? "Cuadre: FALTAN " + CopAmount.format(d) + " en transferencias confirmadas"
                    : "Cuadre: SOBRAN " + CopAmount.format(-d) + " (hay transferencias que el cajero no registró)")
                    .append('\n');
        }
        if (s.note() != null && !s.note().isBlank()) {
            sb.append("Observación: ").append(s.note()).append('\n');
        }
        sb.append("\nGenerado por Vivanet Pay");
        return sb.toString();
    }

    /** Líneas por entidad para mostrar en pantalla. */
    public static String byBankText(List<BankBreakdown> byBank) {
        StringBuilder sb = new StringBuilder();
        for (BankBreakdown b : byBank) {
            sb.append("• ").append(b.bank()).append(": ").append(b.confirmedCount()).append(" confirmados por ")
                    .append(CopAmount.format(b.confirmedTotal()));
            if (b.unconfirmedCount() > 0) {
                sb.append(" (+").append(b.unconfirmedCount()).append(" por verificar)");
            }
            sb.append('\n');
        }
        return sb.toString().stripTrailing();
    }

    private static String clean(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.replaceAll("\\s+", " ").strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static int n(Integer v) {
        return v == null ? 0 : v;
    }

    private static long z(Long v) {
        return v == null ? 0 : v;
    }
}
