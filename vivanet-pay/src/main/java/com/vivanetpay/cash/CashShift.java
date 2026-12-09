package com.vivanetpay.cash;

import java.time.Instant;

/**
 * Turno de caja. Mientras está abierto los totales son null; al cerrar se congelan.
 *
 * @param id               id
 * @param cashier          nombre del cajero
 * @param openedAt         apertura (UTC)
 * @param closedAt         cierre (UTC; null si está abierto)
 * @param declaredTotal    lo que el cajero registró en transferencias (opcional)
 * @param confirmedTotal   pesos confirmados en el turno
 * @param confirmedCount   cantidad de pagos confirmados
 * @param unconfirmedTotal pesos por verificar en el turno
 * @param unconfirmedCount cantidad por verificar
 * @param note             observación del cierre
 */
public record CashShift(long id, String cashier, Instant openedAt, Instant closedAt, Long declaredTotal,
                        Long confirmedTotal, Integer confirmedCount, Long unconfirmedTotal, Integer unconfirmedCount,
                        String note) {

    public boolean isOpen() {
        return closedAt == null;
    }

    /** Diferencia entre lo registrado por el cajero y lo confirmado (positivo = faltan transferencias). */
    public Long difference() {
        return declaredTotal == null || confirmedTotal == null ? null : declaredTotal - confirmedTotal;
    }
}
