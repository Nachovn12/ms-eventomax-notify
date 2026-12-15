package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Servicio de auditoría y registro efectivo de mensajes no entregados leídos desde las DLQ.
 * <p>
 * Extrae únicamente metadata segura (eventId, type, traceId, correlationId y cabeceras {@code x-death})
 * sin registrar payloads completos, datos personales ni credenciales.
 */
@Service
public class DlqAuditService {

    private static final Logger log = LoggerFactory.getLogger(DlqAuditService.class);
    private static final int MAX_RETAINED_RECORDS = 100;
    private static final int MAX_INSPECT_BATCH = 50;
    private static final int MAX_FIELD_LEN = 128;
    private static final String UNKNOWN = "UNKNOWN";

    private static final Set<String> ALLOWED_DLQS = Set.of(
            RabbitMQConfig.Q_CMD_EMAIL_DLQ,
            RabbitMQConfig.Q_CMD_CREW_DLQ,
            RabbitMQConfig.Q_CMD_QUOTE_DLQ
    );

    private final ObjectMapper objectMapper;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final Deque<DlqAuditRecord> recordedHistory = new ConcurrentLinkedDeque<>();

    @Autowired
    public DlqAuditService(ObjectMapper objectMapper, ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.objectMapper = objectMapper;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
    }

    /**
     * Registra metadata segura de un mensaje efectivamente recibido desde una DLQ.
     */
    public DlqAuditRecord recordFromDlqMessage(String dlqQueue, Message message) {
        byte[] body = message != null ? message.getBody() : null;
        Map<String, Object> headers = (message != null && message.getMessageProperties() != null)
                ? message.getMessageProperties().getHeaders()
                : Collections.emptyMap();
        return recordRaw(dlqQueue, body, headers);
    }

    /**
     * Inspecciona de forma acotada y no destructiva los mensajes presentes en una DLQ.
     * Reencola cada mensaje leído ({@code basicNack(tag, false, true)}) en un único lote acotado
     * para conservar la evidencia en RabbitMQ sin generar ciclos infinitos.
     */
    public List<DlqAuditRecord> inspectDlq(String dlqQueue, int maxMessages) {
        if (dlqQueue == null || !ALLOWED_DLQS.contains(dlqQueue)) {
            throw new IllegalArgumentException("Cola DLQ no permitida: " + sanitize(dlqQueue));
        }
        int limit = Math.max(1, Math.min(maxMessages, MAX_INSPECT_BATCH));
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (rabbitTemplate == null) {
            throw new IllegalStateException("RabbitTemplate no disponible para inspeccionar DLQ");
        }

        return rabbitTemplate.execute(channel -> {
            List<DlqAuditRecord> inspected = new ArrayList<>();
            List<Long> deliveryTagsToRequeue = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                GetResponse response = channel.basicGet(dlqQueue, false);
                if (response == null) {
                    break;
                }
                Map<String, Object> headers = (response.getProps() != null && response.getProps().getHeaders() != null)
                        ? response.getProps().getHeaders()
                        : Collections.emptyMap();
                inspected.add(recordRaw(dlqQueue, response.getBody(), headers));
                deliveryTagsToRequeue.add(response.getEnvelope().getDeliveryTag());
            }
            for (Long tag : deliveryTagsToRequeue) {
                channel.basicNack(tag, false, true);
            }
            return inspected;
        });
    }

    public List<DlqAuditRecord> getRecentRecords() {
        return List.copyOf(recordedHistory);
    }

    private DlqAuditRecord recordRaw(String dlqQueue, byte[] body, Map<String, Object> headers) {
        String safeQueue = sanitize(dlqQueue);
        String eventId = UNKNOWN;
        String messageType = UNKNOWN;
        String traceId = UNKNOWN;
        String correlationId = UNKNOWN;

        if (body != null && body.length > 0) {
            try {
                JsonNode root = objectMapper.readTree(new String(body, StandardCharsets.UTF_8));
                if (root != null && root.isObject()) {
                    eventId = readTextOrDefault(root, "eventId", UNKNOWN);
                    messageType = readTextOrDefault(root, "type", UNKNOWN);
                    traceId = readTextOrDefault(root, "traceId", UNKNOWN);
                    correlationId = readTextOrDefault(root, "correlationId", UNKNOWN);
                }
            } catch (Exception _) {
                // Payload malformado o no JSON: se registra con valores UNKNOWN sin abortar auditoría.
            }
        }

        XDeathMetadata xDeath = extractXDeath(headers);
        Instant now = Instant.now();

        DlqAuditRecord record = new DlqAuditRecord(
                safeQueue,
                eventId,
                messageType,
                traceId,
                correlationId,
                xDeath.reason(),
                xDeath.originQueue(),
                xDeath.originExchange(),
                xDeath.count(),
                now
        );

        log.warn("[DLQ_AUDIT_RECORDED] dlq={}, eventId={}, type={}, traceId={}, correlationId={}, reason={}, originQueue={}, originExchange={}, xDeathCount={}, recordedAt={}",
                record.dlqQueue(),
                record.eventId(),
                record.messageType(),
                record.traceId(),
                record.correlationId(),
                record.deathReason(),
                record.originQueue(),
                record.originExchange(),
                record.xDeathCount(),
                record.recordedAt());

        recordedHistory.addFirst(record);
        while (recordedHistory.size() > MAX_RETAINED_RECORDS) {
            recordedHistory.pollLast();
        }
        return record;
    }

    private static String readTextOrDefault(JsonNode root, String field, String fallback) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return fallback;
        }
        String value = node.asString();
        return (value == null || value.isBlank()) ? fallback : sanitize(value);
    }

    private static XDeathMetadata extractXDeath(Map<String, Object> headers) {
        if (headers == null || headers.isEmpty()) {
            return XDeathMetadata.EMPTY;
        }
        Object rawXDeath = headers.get("x-death");
        if (!(rawXDeath instanceof List<?> entries) || entries.isEmpty()) {
            return XDeathMetadata.EMPTY;
        }
        Object firstObj = entries.get(0);
        if (!(firstObj instanceof Map<?, ?> first)) {
            return XDeathMetadata.EMPTY;
        }
        String reason = sanitizeObj(first.get("reason"));
        String queue = sanitizeObj(first.get("queue"));
        String exchange = sanitizeObj(first.get("exchange"));
        long count = 0L;
        Object rawCount = first.get("count");
        if (rawCount instanceof Number num) {
            count = num.longValue();
        }
        return new XDeathMetadata(reason, queue, exchange, count);
    }

    private static String sanitizeObj(Object value) {
        return value == null ? UNKNOWN : sanitize(value.toString());
    }

    static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNKNOWN;
        }
        String cleaned = raw.replaceAll("[\\r\\n\\t\\p{Cntrl}]", "_").trim();
        if (cleaned.isEmpty()) {
            return UNKNOWN;
        }
        return cleaned.length() > MAX_FIELD_LEN ? cleaned.substring(0, MAX_FIELD_LEN) : cleaned;
    }

    private record XDeathMetadata(String reason, String originQueue, String originExchange, long count) {
        static final XDeathMetadata EMPTY = new XDeathMetadata(UNKNOWN, UNKNOWN, UNKNOWN, 0L);
    }
}
