package com.vivanetpay.reporting;

import java.util.List;

/**
 * Totales de un periodo (turno de caja, día). Confirmados y por verificar van separados (RF-011).
 *
 * @param confirmedTotal   pesos confirmados
 * @param confirmedCount   cantidad confirmados
 * @param unconfirmedTotal pesos por verificar
 * @param unconfirmedCount cantidad por verificar
 * @param byBank           desglose por entidad
 */
public record PeriodTotals(long confirmedTotal, int confirmedCount, long unconfirmedTotal, int unconfirmedCount,
                           List<BankBreakdown> byBank) {
    public PeriodTotals {
        byBank = List.copyOf(byBank);
    }

    public static PeriodTotals empty() {
        return new PeriodTotals(0, 0, 0, 0, List.of());
    }
}
