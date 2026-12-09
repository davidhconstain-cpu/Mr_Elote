package com.vivanetpay.licensing;

/** Estado local de la licencia (DP-07). */
public enum LicenseStatus {
    /** Dentro del mes de prueba gratuita. */
    PRUEBA_ACTIVA("Prueba gratuita"),
    /** Prueba vencida y sin código de activación. */
    PRUEBA_VENCIDA("Prueba vencida"),
    /** Se detectó reloj del equipo retrocedido (R-09). Persiste hasta activar un código válido. */
    SOSPECHOSO("Fecha del equipo inconsistente"),
    /** Licencia pagada vigente (o dentro de los días de gracia tras vencer). */
    ACTIVA("Licencia activa"),
    /** La licencia pagada venció (incluidos los días de gracia). */
    LICENCIA_VENCIDA("Licencia vencida");

    private final String label;

    LicenseStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** @return true si este estado permite capturar pagos. */
    public boolean allowsCapture() {
        return this == PRUEBA_ACTIVA || this == ACTIVA;
    }
}
