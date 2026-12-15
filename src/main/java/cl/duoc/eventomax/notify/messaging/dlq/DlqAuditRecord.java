package cl.duoc.eventomax.notify.messaging.dlq;

import java.time.Instant;

/**
 * Registro sanitizado de un mensaje no entregado leído directamente desde una DLQ de RabbitMQ.
 * No almacena payloads completos ni información personal o credenciales.
 */
public record DlqAuditRecord(
        String dlqQueue,
        String eventId,
        String messageType,
        String traceId,
        String correlationId,
        String deathReason,
        String originQueue,
        String originExchange,
        long xDeathCount,
        Instant recordedAt
) {}
