package com.vivanetpay.validation;

import java.util.Objects;

/**
 * Decisión del motor de idempotencia.
 *
 * @param outcome        NUEVO, DUPLICADO, AMBIGUO o CORROBORA (mismo pago ya confirmado por otra fuente; el servicio
 *                       de ingesta lo registra como DUPLICADO solo si este aviso también pasa su regla de confianza,
 *                       si no lo trata como AMBIGUO)
 * @param idempotencyKey clave calculada ("ext:FUENTE:id" o "fp:huella")
 * @param fingerprint    huella SHA-256
 * @param matchedEventId evento coincidente (DUPLICADO/AMBIGUO), nullable
 * @param reason         motivo en español (nullable para NUEVO)
 */
public record IdempotencyDecision(Outcome outcome, String idempotencyKey, String fingerprint,
                                  Long matchedEventId, String reason) {
    public enum Outcome { NUEVO, DUPLICADO, AMBIGUO, CORROBORA }

    public IdempotencyDecision {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(fingerprint, "fingerprint");
    }

    public boolean isDuplicate() {
        return outcome == Outcome.DUPLICADO;
    }

    public boolean isAmbiguous() {
        return outcome == Outcome.AMBIGUO;
    }

    public boolean isCorroboration() {
        return outcome == Outcome.CORROBORA;
    }

    /** La misma decisión degradada a AMBIGUO (cuando una corroboración no pasa la política). */
    public IdempotencyDecision asAmbiguous() {
        return new IdempotencyDecision(Outcome.AMBIGUO, idempotencyKey, fingerprint, matchedEventId, reason);
    }
}
