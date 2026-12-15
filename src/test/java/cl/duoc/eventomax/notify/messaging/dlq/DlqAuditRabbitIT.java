package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import cl.duoc.eventomax.notify.messaging.common.MessageEnvelope;
import cl.duoc.eventomax.notify.messaging.crew.CrewTicketPayload;
import cl.duoc.eventomax.notify.messaging.email.EmailProductionStatusPayload;
import cl.duoc.eventomax.notify.messaging.quote.QuoteCommandPayload;
import cl.duoc.eventomax.notify.sender.CrewTicketSender;
import cl.duoc.eventomax.notify.sender.EmailSender;
import cl.duoc.eventomax.notify.sender.QuoteGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:notify_dlq_it;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;INIT=CREATE SCHEMA IF NOT EXISTS notify",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.flyway.enabled=false",
                "eventomax.notify.closure.enabled=false",
                "eventomax.notify.retry.max-attempts=2",
                "eventomax.notify.retry.initial-interval-ms=20",
                "eventomax.notify.quote.provider=legacy",
                "eventomax.notify.quote.output-dir=./target/test-dlq-quotes"
        }
)
@Testcontainers
@Import(DlqAuditRabbitIT.TestConfig.class)
class DlqAuditRabbitIT {

    @Container
    static final GenericContainer<?> RABBITMQ = new GenericContainer<>(DockerImageName.parse("rabbitmq:4.3.6-management"))
            .withExposedPorts(5672)
            .withEnv("RABBITMQ_DEFAULT_USER", "guest")
            .withEnv("RABBITMQ_DEFAULT_PASS", "guest");

    @DynamicPropertySource
    static void rabbitProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", () -> RABBITMQ.getMappedPort(5672));
        registry.add("spring.rabbitmq.username", () -> "guest");
        registry.add("spring.rabbitmq.password", () -> "guest");
    }

    @TestConfiguration
    static class TestConfig {
        static final List<Long> SENT_EMAIL_PRODUCTIONS = new CopyOnWriteArrayList<>();
        static final List<Long> SENT_CREW_PRODUCTIONS = new CopyOnWriteArrayList<>();
        static final List<String> GENERATED_QUOTES = new CopyOnWriteArrayList<>();

        @Bean
        @Primary
        EmailSender testEmailSender() {
            return payload -> SENT_EMAIL_PRODUCTIONS.add(payload.productionId());
        }

        @Bean
        @Primary
        CrewTicketSender testCrewTicketSender() {
            return payload -> SENT_CREW_PRODUCTIONS.add(payload.productionId());
        }

        @Bean
        @Primary
        QuoteGenerator testQuoteGenerator() {
            return envelope -> {
                GENERATED_QUOTES.add(envelope.eventId());
                return Path.of("./target/test-dlq-quotes/test.pdf");
            };
        }
    }

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoSpyBean
    private DlqAuditService dlqAuditService;

    @Autowired
    private DlqCommandListener dlqCommandListener;

    @Autowired
    private RabbitListenerEndpointRegistry registry;

    @Test
    void autoConsumeRemainsDisabledByDefault() {
        var dlqContainer = registry.getListenerContainer("dlqAuditListener");
        assertNotNull(dlqContainer);
        assertFalse(dlqContainer.isRunning(), "dlqAuditListener debe permanecer detenido por defecto");
    }

    @Test
    void validMessagesAckAndInvalidMessagesReachDlqAndAreRecordedFromDlqAcrossAllThreeFlows() {
        String validEmailId = UUID.randomUUID().toString();
        String validCrewId = UUID.randomUUID().toString();
        String validQuoteId = UUID.randomUUID().toString();

        sendEnvelope(RabbitMQConfig.RK_EMAIL_SEND, new MessageEnvelope<>(
                "SendProductionStatusEmail", validEmailId, "trace-e", "corr-e", Instant.now().toString(),
                new EmailProductionStatusPayload(101L, "org-1", "ok@example.com", "Prod 1", "CONFIRMADO", "2026-12-20T10:00:00Z", "Sala 1")));
        sendEnvelope(RabbitMQConfig.RK_CREW_TICKET, new MessageEnvelope<>(
                "GenerateCrewTicket", validCrewId, "trace-c", "corr-c", Instant.now().toString(),
                new CrewTicketPayload(202L, "Prod 2", "CONFIRMADO", "2026-12-20T10:00:00Z", "Sala 2")));
        sendEnvelope(RabbitMQConfig.RK_QUOTE_GEN, new MessageEnvelope<>(
                "GenerateClosingQuote", validQuoteId, "trace-q", "corr-q", Instant.now().toString(),
                new QuoteCommandPayload(303L, "Prod 3", "org-3", "CERRADO", "2026-12-20T10:00:00Z", "Sala 3", "Equipo A")));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertTrue(TestConfig.SENT_EMAIL_PRODUCTIONS.contains(101L));
            assertTrue(TestConfig.SENT_CREW_PRODUCTIONS.contains(202L));
            assertTrue(TestConfig.GENERATED_QUOTES.contains(validQuoteId));
        });

        // Mensajes inválidos en los 3 flujos -> NACK sin requeue -> DLQ -> lectura y registro desde DLQ
        String badEmailId = "bad-email-" + UUID.randomUUID();
        String badCrewId = "bad-crew-" + UUID.randomUUID();
        String badQuoteId = "bad-quote-" + UUID.randomUUID();

        sendRawJson(RabbitMQConfig.RK_EMAIL_SEND, "{\"eventId\":\"" + badEmailId + "\",\"type\":\"INVALID_EMAIL_TYPE\",\"traceId\":\"tr-bad-e\",\"correlationId\":\"cr-bad-e\",\"payload\":{}}");
        sendRawJson(RabbitMQConfig.RK_CREW_TICKET, "{\"eventId\":\"" + badCrewId + "\",\"type\":\"INVALID_CREW_TYPE\",\"traceId\":\"tr-bad-c\",\"correlationId\":\"cr-bad-c\",\"payload\":{}}");
        sendRawJson(RabbitMQConfig.RK_QUOTE_GEN, "{\"eventId\":\"" + badQuoteId + "\",\"type\":\"INVALID_QUOTE_TYPE\",\"traceId\":\"tr-bad-q\",\"correlationId\":\"cr-bad-q\",\"payload\":{}}");

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_EMAIL_DLQ));
            assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_CREW_DLQ));
            assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_QUOTE_DLQ));
        });

        List<DlqAuditRecord> emailRecords = dlqAuditService.inspectDlq(RabbitMQConfig.Q_CMD_EMAIL_DLQ, 10);
        List<DlqAuditRecord> crewRecords = dlqAuditService.inspectDlq(RabbitMQConfig.Q_CMD_CREW_DLQ, 10);
        List<DlqAuditRecord> quoteRecords = dlqAuditService.inspectDlq(RabbitMQConfig.Q_CMD_QUOTE_DLQ, 10);

        assertEquals(1, emailRecords.size());
        assertEquals(badEmailId, emailRecords.get(0).eventId());
        assertEquals("rejected", emailRecords.get(0).deathReason());
        assertEquals(RabbitMQConfig.Q_CMD_EMAIL, emailRecords.get(0).originQueue());

        assertEquals(1, crewRecords.size());
        assertEquals(badCrewId, crewRecords.get(0).eventId());
        assertEquals("rejected", crewRecords.get(0).deathReason());
        assertEquals(RabbitMQConfig.Q_CMD_CREW, crewRecords.get(0).originQueue());

        assertEquals(1, quoteRecords.size());
        assertEquals(badQuoteId, quoteRecords.get(0).eventId());
        assertEquals("rejected", quoteRecords.get(0).deathReason());
        assertEquals(RabbitMQConfig.Q_CMD_QUOTE, quoteRecords.get(0).originQueue());

        // Conservación no destructiva: los mensajes siguen en sus DLQ después de inspectDlq
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_EMAIL_DLQ));
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_CREW_DLQ));
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_QUOTE_DLQ));

        // 3. Fallo de auditoría en consumo controlado: conserva mensajes, detiene listener y luego recupera
        var dlqContainer = registry.getListenerContainer(DlqCommandListener.LISTENER_ID);
        assertNotNull(dlqContainer);

        org.mockito.Mockito.doThrow(new RuntimeException("Simulated audit outage"))
                .when(dlqAuditService).recordFromDlqMessage(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any());

        dlqCommandListener.resetFailureCounter();
        dlqContainer.start();

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertFalse(dlqContainer.isRunning(), "El listener debe detenerse de forma acotada tras alcanzar el máximo de fallos"));

        // Los 3 mensajes originales siguen conservados en sus DLQs (no se descartaron ni hubo ciclo infinito)
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_EMAIL_DLQ));
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_CREW_DLQ));
        assertEquals(1, queueMessageCount(RabbitMQConfig.Q_CMD_QUOTE_DLQ));

        // Recuperación controlada tras restablecer el servicio de auditoría
        org.mockito.Mockito.reset(dlqAuditService);
        dlqCommandListener.resetFailureCounter();
        dlqContainer.start();

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertEquals(0, queueMessageCount(RabbitMQConfig.Q_CMD_EMAIL_DLQ));
            assertEquals(0, queueMessageCount(RabbitMQConfig.Q_CMD_CREW_DLQ));
            assertEquals(0, queueMessageCount(RabbitMQConfig.Q_CMD_QUOTE_DLQ));
        });
        dlqContainer.stop();
    }

    private void sendEnvelope(String routingKey, MessageEnvelope<?> envelope) {
        byte[] bytes = objectMapper.writeValueAsString(envelope).getBytes(StandardCharsets.UTF_8);
        sendRawJson(routingKey, new String(bytes, StandardCharsets.UTF_8));
    }

    private void sendRawJson(String routingKey, String json) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbitTemplate.send(RabbitMQConfig.CMD_DIRECT_EXCHANGE, routingKey,
                new Message(json.getBytes(StandardCharsets.UTF_8), props));
    }

    private int queueMessageCount(String queueName) {
        Properties props = amqpAdmin.getQueueProperties(queueName);
        if (props == null || !props.containsKey("QUEUE_MESSAGE_COUNT")) {
            return 0;
        }
        return ((Number) props.get("QUEUE_MESSAGE_COUNT")).intValue();
    }
}
