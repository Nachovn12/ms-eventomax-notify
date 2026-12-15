package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class DlqAuditServiceTest {

    @SuppressWarnings("unchecked")
    private final DlqAuditService service = new DlqAuditService(new ObjectMapper(), mock(ObjectProvider.class));

    @Test
    void recordFromDlqMessageExtractsMetadataAndXDeathWithoutFullPayload() {
        String body = """
                {
                  "eventId": "evt-dlq-001",
                  "type": "GenerateQuote",
                  "traceId": "trace-123",
                  "correlationId": "corr-456",
                  "payload": { "secretEmail": "private@example.com" }
                }
                """;
        MessageProperties props = new MessageProperties();
        props.setHeader("x-death", List.of(Map.of(
                "reason", "rejected",
                "queue", RabbitMQConfig.Q_CMD_QUOTE,
                "exchange", RabbitMQConfig.CMD_DIRECT_EXCHANGE,
                "count", 1L
        )));

        DlqAuditRecord record = service.recordFromDlqMessage(
                RabbitMQConfig.Q_CMD_QUOTE_DLQ,
                new Message(body.getBytes(StandardCharsets.UTF_8), props));

        assertEquals(RabbitMQConfig.Q_CMD_QUOTE_DLQ, record.dlqQueue());
        assertEquals("evt-dlq-001", record.eventId());
        assertEquals("GenerateQuote", record.messageType());
        assertEquals("trace-123", record.traceId());
        assertEquals("corr-456", record.correlationId());
        assertEquals("rejected", record.deathReason());
        assertEquals(RabbitMQConfig.Q_CMD_QUOTE, record.originQueue());
        assertEquals(RabbitMQConfig.CMD_DIRECT_EXCHANGE, record.originExchange());
        assertEquals(1L, record.xDeathCount());
        assertNotNull(record.recordedAt());
    }

    @Test
    void recordFromDlqMessageHandlesMalformedBodyAndMissingHeadersSafely() {
        MessageProperties props = new MessageProperties();
        Message malformed = new Message("not-json-\r\n-data".getBytes(StandardCharsets.UTF_8), props);

        DlqAuditRecord record = service.recordFromDlqMessage(RabbitMQConfig.Q_CMD_EMAIL_DLQ, malformed);

        assertEquals(RabbitMQConfig.Q_CMD_EMAIL_DLQ, record.dlqQueue());
        assertEquals("UNKNOWN", record.eventId());
        assertEquals("UNKNOWN", record.messageType());
        assertEquals("UNKNOWN", record.deathReason());
        assertEquals(0L, record.xDeathCount());
    }

    @Test
    void sanitizeStripsControlCharactersToPreventLogInjection() {
        String dirty = "evt-1\r\nFAKE_LOG_LINE\t";
        assertEquals("evt-1__FAKE_LOG_LINE_", DlqAuditService.sanitize(dirty));
    }

    @Test
    void inspectDlqRejectsNonDlqQueueNames() {
        assertThrows(IllegalArgumentException.class,
                () -> service.inspectDlq(RabbitMQConfig.Q_CMD_EMAIL, 5));
    }
}
