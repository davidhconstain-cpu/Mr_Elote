package com.vivanetpay.validation;

import java.time.Duration;
import java.util.Objects;

/**
 * Motor de idempotencia (RN-004, RN-005, RF-010, RNF-005, CP-009, CP-014).
 * <ol>
 *   <li>Si hay identificador externo: clave {@code ext:FUENTE:id}. Coincidencia exacta => DUPLICADO.</li>
 *   <li>Si no: clave {@code fp:huella} con la huella SHA-256 de campos normalizados. Coincidencia => DUPLICADO.</li>
 *   <li>Coincidencia parcial (mismo importe, remitente compatible, ventana corta) con un evento de OTRA fuente,
 *       o sin identificador externo en alguno de los dos => AMBIGUO (va a PENDIENTE_REVISION con motivo).</li>
 *   <li>Excepción: si el evento de la otra fuente ya está CONFIRMADO, ambos traen id externo, el remitente coincide
 *       exactamente y ese evento aún no tiene corroboración => CORROBORA (el mismo pago visto por los dos canales).</li>
 *   <li>Misma fuente, ids externos distintos, texto idéntico y menos de {@link #REPEAT_WINDOW} => AMBIGUO
 *       (aviso repetido; evita contar dos veces una notificación republicada).</li>
 * </ol>
 * La garantía final ante carreras la da la restricción UNIQUE de {@code payment_event.idempotency_key}
 * en la base de datos; el servicio de ingesta reintenta la decisión si la inserción viola la restricción.
 */
public final class IdempotencyEngine {
    /** Ventana por defecto para coincidencias parciales. */
    public static final Duration DEFAULT_SIMILARITY_WINDOW = Duration.ofMinutes(10);
    /**
     * Ventana para tratar como posible repetición un aviso de la MISMA fuente con id externo distinto pero texto
     * idéntico (p. ej. Nequi vuelve a publicar la notificación y MacroDroid genera otro id).
     */
    public static final Duration REPEAT_WINDOW = Duration.ofMinutes(3);

    private final IdempotencyLookup lookup;
    private final Duration similarityWindow;

    /** Motor sin lookup fijo: usar {@link #evaluate(EventCandidate, IdempotencyLookup)}. */
    public IdempotencyEngine(Duration similarityWindow) {
        this.lookup = null;
        this.similarityWindow = Objects.requireNonNull(similarityWindow, "similarityWindow");
    }

    public IdempotencyEngine(IdempotencyLookup lookup) {
        this(lookup, DEFAULT_SIMILARITY_WINDOW);
    }

    public IdempotencyEngine(IdempotencyLookup lookup, Duration similarityWindow) {
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.similarityWindow = Objects.requireNonNull(similarityWindow, "similarityWindow");
    }

    public Duration similarityWindow() {
        return similarityWindow;
    }

    /** Clave de idempotencia de un candidato. */
    public static String idempotencyKey(EventCandidate c, String fingerprint) {
        if (c.externalId() != null && !c.externalId().isBlank()) {
            return "ext:" + c.source().name() + ":" + c.externalId().trim();
        }
        return "fp:" + fingerprint;
    }

    /** Evalúa con el lookup del constructor. */
    public IdempotencyDecision evaluate(EventCandidate c) {
        if (lookup == null) {
            throw new IllegalStateException("Motor creado sin lookup; use evaluate(candidate, lookup)");
        }
        return evaluate(c, lookup);
    }

    /**
     * Evalúa con un lookup explícito (p. ej. ligado a la conexión de la transacción SQL en curso, para que
     * la decisión y la inserción sean atómicas).
     */
    public IdempotencyDecision evaluate(EventCandidate c, IdempotencyLookup lookup) {
        String fp = Fingerprint.of(c);
        String key = idempotencyKey(c, fp);

        var byKey = lookup.findByIdempotencyKey(key);
        if (byKey.isPresent()) {
            String why = key.startsWith("ext:")
                    ? "Mismo identificador externo que el evento #" + byKey.get()
                    : "Misma huella de contenido que el evento #" + byKey.get();
            return new IdempotencyDecision(IdempotencyDecision.Outcome.DUPLICADO, key, fp, byKey.get(), why);
        }
        if (c.externalId() == null) {
            var byFp = lookup.findByFingerprint(fp);
            if (byFp.isPresent()) {
                return new IdempotencyDecision(IdempotencyDecision.Outcome.DUPLICADO, key, fp, byFp.get(),
                        "Misma huella de contenido que el evento #" + byFp.get());
            }
        }
        if (c.amount() != null) {
            String sender = TextNormalizer.normalize(c.sender());
            String text = TextNormalizer.normalize(c.rawText());
            IdempotencyDecision ambiguous = null;
            for (var s : lookup.findSameAmountBetween(c.amount(),
                    c.occurredAt().minus(similarityWindow), c.occurredAt().plus(similarityWindow))) {
                String otherSender = TextNormalizer.normalize(s.sender());
                boolean senderCompatible = sender.isEmpty() || otherSender.isEmpty() || sender.equals(otherSender);
                if (!senderCompatible) {
                    continue;
                }
                boolean otherSource = s.source() != c.source();
                boolean bothIds = c.externalId() != null && s.externalId() != null;
                if (otherSource && bothIds && !sender.isEmpty() && sender.equals(otherSender) && s.confirmed()
                        && !s.corroborated()) {
                    // El mismo pago avisado por el otro canal (p. ej. correo de Gmail tras la notificación del
                    // celular). Se empareja 1 a 1: cada pago confirmado acepta una sola corroboración.
                    return new IdempotencyDecision(IdempotencyDecision.Outcome.CORROBORA, key, fp, s.eventId(),
                            "Mismo pago ya registrado por " + s.source() + " (evento #" + s.eventId()
                                    + "): mismo importe y remitente en ventana de " + similarityWindow.toMinutes() + " min");
                }
                if (ambiguous != null) {
                    continue;
                }
                boolean repeatedText = !otherSource && bothIds && !text.isEmpty()
                        && text.equals(TextNormalizer.normalize(s.rawText()))
                        && Duration.between(s.occurredAt(), c.occurredAt()).abs().compareTo(REPEAT_WINDOW) <= 0;
                if (otherSource || !bothIds) {
                    ambiguous = new IdempotencyDecision(IdempotencyDecision.Outcome.AMBIGUO, key, fp, s.eventId(),
                            "Posible duplicado del evento #" + s.eventId() + " (" + s.source()
                                    + "): mismo importe y remitente compatible en ventana de "
                                    + similarityWindow.toMinutes() + " min");
                } else if (repeatedText) {
                    ambiguous = new IdempotencyDecision(IdempotencyDecision.Outcome.AMBIGUO, key, fp, s.eventId(),
                            "Posible aviso repetido del evento #" + s.eventId() + ": mismo texto, mismo importe y "
                                    + "misma fuente en menos de " + REPEAT_WINDOW.toMinutes() + " min");
                }
            }
            if (ambiguous != null) {
                return ambiguous;
            }
        }
        return new IdempotencyDecision(IdempotencyDecision.Outcome.NUEVO, key, fp, null, null);
    }
}
