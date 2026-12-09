package com.vivanetpay.summary;

import com.vivanetpay.cash.CashShift;
import com.vivanetpay.domain.AppTime;
import com.vivanetpay.domain.CopAmount;
import com.vivanetpay.reporting.BankBreakdown;
import com.vivanetpay.reporting.HistoryRow;
import com.vivanetpay.reporting.PeriodTotals;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Resumen de un día para el dueño del negocio.
 *
 * @param day           día local de Colombia
 * @param totals        totales del día
 * @param previous      totales del día anterior (comparación)
 * @param largest       pago confirmado más grande (nullable)
 * @param pendingReview pagos en la bandeja de revisión (todas las fechas)
 * @param shifts        cierres de caja del día
 */
public record DailySummary(LocalDate day, PeriodTotals totals, PeriodTotals previous, HistoryRow largest,
                           int pendingReview, List<CashShift> shifts) {
    private static final Locale ES_CO = Locale.of("es", "CO");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("h:mm a", ES_CO);

    public DailySummary {
        shifts = List.copyOf(shifts);
    }

    public String subject(String businessName) {
        return "Resumen Vivanet Pay " + dayText() + (blank(businessName) ? "" : " — " + businessName.strip())
                + ": " + CopAmount.format(totals.confirmedTotal());
    }

    /** «martes 9 de diciembre de 2026». */
    public String dayText() {
        return day.getDayOfWeek().getDisplayName(TextStyle.FULL, ES_CO) + " " + day.getDayOfMonth() + " de "
                + day.getMonth().getDisplayName(TextStyle.FULL, ES_CO) + " de " + day.getYear();
    }

    public String text(String businessName) {
        StringBuilder sb = new StringBuilder();
        sb.append("RESUMEN DEL DÍA");
        if (!blank(businessName)) {
            sb.append(" — ").append(businessName.strip());
        }
        sb.append('\n').append(capitalize(dayText())).append("\n\n");

        sb.append("Transferencias confirmadas: ").append(totals.confirmedCount()).append(" por ")
                .append(CopAmount.format(totals.confirmedTotal())).append('\n');
        for (BankBreakdown b : totals.byBank()) {
            if (b.confirmedCount() > 0) {
                sb.append("  • ").append(b.bank()).append(": ").append(b.confirmedCount()).append(" por ")
                        .append(CopAmount.format(b.confirmedTotal())).append('\n');
            }
        }
        if (previous != null) {
            sb.append("Día anterior: ").append(previous.confirmedCount()).append(" por ")
                    .append(CopAmount.format(previous.confirmedTotal())).append(change()).append('\n');
        }
        if (totals.unconfirmedCount() > 0) {
            sb.append("Por verificar (no sumadas): ").append(totals.unconfirmedCount()).append(" por ")
                    .append(CopAmount.format(totals.unconfirmedTotal())).append('\n');
        }
        if (largest != null && largest.amount() != null) {
            sb.append("Pago más grande: ").append(CopAmount.format(largest.amount()));
            if (!blank(largest.sender())) {
                sb.append(" de ").append(largest.sender().strip());
            }
            if (largest.occurredAt() != null) {
                sb.append(" a las ").append(HOUR.format(AppTime.toLocal(largest.occurredAt())));
            }
            sb.append('\n');
        }

        sb.append("\nCIERRES DE CAJA\n");
        if (shifts.isEmpty()) {
            sb.append("  No se cerraron turnos hoy.\n");
        }
        for (CashShift s : shifts) {
            sb.append("  • ").append(s.cashier()).append(" (").append(HOUR.format(AppTime.toLocal(s.openedAt())))
                    .append(" a ").append(HOUR.format(AppTime.toLocal(s.closedAt()))).append("): ")
                    .append(s.confirmedCount()).append(" por ").append(CopAmount.format(z(s.confirmedTotal())));
            Long d = s.difference();
            if (d != null) {
                sb.append(d == 0 ? " — cuadre OK" : d > 0 ? " — FALTAN " + CopAmount.format(d)
                        : " — sobran " + CopAmount.format(-d));
            }
            sb.append('\n');
        }

        sb.append("\nPARA REVISAR\n");
        if (pendingReview == 0 && totals.unconfirmedCount() == 0
                && shifts.stream().noneMatch(s -> s.difference() != null && s.difference() > 0)) {
            sb.append("  Todo en orden.\n");
        } else {
            if (pendingReview > 0) {
                sb.append("  • ").append(pendingReview)
                        .append(" pago(s) en Pendientes: confírmalos o descártalos en Vivanet Pay.\n");
            }
            if (totals.unconfirmedCount() > 0) {
                sb.append("  • ").append(totals.unconfirmedCount())
                        .append(" pago(s) sin confirmar: verifícalos en la app de tu banco antes de entregar.\n");
            }
            shifts.stream().filter(s -> s.difference() != null && s.difference() > 0).forEach(s ->
                    sb.append("  • Faltante en el turno de ").append(s.cashier()).append(": ")
                            .append(CopAmount.format(s.difference())).append(".\n"));
        }
        sb.append("\nEnviado automáticamente por Vivanet Pay.");
        return sb.toString();
    }

    private String change() {
        if (previous.confirmedTotal() <= 0) {
            return "";
        }
        long pct = Math.round((totals.confirmedTotal() - previous.confirmedTotal()) * 100.0 / previous.confirmedTotal());
        return pct == 0 ? " (igual que hoy)" : " (hoy " + (pct > 0 ? "+" : "") + pct + " %)";
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static long z(Long v) {
        return v == null ? 0 : v;
    }
}
