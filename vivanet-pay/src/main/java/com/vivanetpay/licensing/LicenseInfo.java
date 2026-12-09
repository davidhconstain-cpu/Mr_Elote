package com.vivanetpay.licensing;

import java.time.Instant;

/**
 * Instantánea del estado de licencia para la UI.
 *
 * @param status           estado
 * @param trialStartedAt   inicio de la prueba (UTC)
 * @param trialEndsAt      fin de la prueba (UTC)
 * @param lastCheckAt      última verificación (UTC)
 * @param daysRemaining    días restantes de la prueba o de la licencia (0 si vencida)
 * @param message          mensaje en español claro con acción recomendada
 * @param equipmentCode    código de este equipo (lo pide el proveedor para emitir el código de activación)
 * @param customer         negocio a nombre de quien está la licencia (null en prueba)
 * @param plan             plan (MENSUAL, ANUAL, ...; null en prueba)
 * @param licenseExpiresAt fin de la licencia pagada (UTC; null en prueba)
 */
public record LicenseInfo(LicenseStatus status, Instant trialStartedAt, Instant trialEndsAt, Instant lastCheckAt,
                          long daysRemaining, String message, String equipmentCode, String customer, String plan,
                          Instant licenseExpiresAt) {

    /** Días antes del fin desde los que se avisa en un aviso destacado. */
    public static final int WARN_DAYS = 5;

    /** @return true si todavía captura pero le quedan pocos días (mostrar recordatorio). */
    public boolean expiringSoon() {
        return status.allowsCapture() && daysRemaining <= WARN_DAYS;
    }

    /** Nombre legible del plan, o «Prueba gratuita». */
    public String planLabel() {
        if (plan == null) {
            return "Prueba gratuita";
        }
        return LicenseCode.planLabel(plan).orElse(plan);
    }
}
