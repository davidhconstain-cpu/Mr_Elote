package com.vivanetpay.validation;

import com.vivanetpay.domain.EventSource;
import com.vivanetpay.domain.EventStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Consultas que necesita el {@link IdempotencyEngine}. Implementado por la persistencia
 * ({@code PaymentEventRepository}). Solo consideran eventos "originales" (no marcados DUPLICADO).
 */
public interface IdempotencyLookup {

    /** Evento original con esa clave de idempotencia. */
    Optional<Long> findByIdempotencyKey(String idempotencyKey);

    /** Evento original con la misma huella. */
    Optional<Long> findByFingerprint(String fingerprint);

    /** Eventos originales con el mismo importe cuya fecha efectiva cae en [from, to]. */
    List<SimilarEvent> findSameAmountBetween(long amount, Instant from, Instant to);

    /**
     * Evento similar para detectar coincidencias parciales (CP-014).
     *
     * @param status       estado actual del evento (nullable en pruebas)
     * @param corroborated true si otro evento de OTRA fuente ya quedó registrado como su corroboración
     * @param rawText      texto original (para detectar avisos repetidos de la misma fuente), nullable
     */
    record SimilarEvent(long eventId, EventSource source, String externalId, String sender, Instant occurredAt,
                        EventStatus status, boolean corroborated, String rawText) {
        public SimilarEvent(long eventId, EventSource source, String externalId, String sender, Instant occurredAt) {
            this(eventId, source, externalId, sender, occurredAt, null, false, null);
        }

        /** Confirmado (automática o manualmente) y por tanto ya contado. */
        public boolean confirmed() {
            return status == EventStatus.VALIDADO_POR_FUENTE || status == EventStatus.ANUNCIADO;
        }
    }
}
