package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DlqCommandListenerTest {

    @Test
    @SuppressWarnings("unchecked")
    void handleDeadLetterAcksOnlyAfterSuccessfulAuditAndResetsFailures() throws Exception {
        DlqAuditService auditService = mock(DlqAuditService.class);
        ObjectProvider<RabbitListenerEndpointRegistry> registryProvider = mock(ObjectProvider.class);
        DlqCommandListener listener = new DlqCommandListener(auditService, registryProvider, 2);

        Channel channel = mock(Channel.class);
        Message msg = new Message("{}".getBytes(StandardCharsets.UTF_8), new MessageProperties());

        when(auditService.recordFromDlqMessage(anyString(), any()))
                .thenThrow(new RuntimeException("Simulated audit failure"))
                .thenReturn(new DlqAuditRecord(
                        RabbitMQConfig.Q_CMD_EMAIL_DLQ, "evt-1", "SendProductionStatusEmail",
                        "tr-1", "cr-1", "rejected", RabbitMQConfig.Q_CMD_EMAIL,
                        RabbitMQConfig.CMD_DIRECT_EXCHANGE, 1L, Instant.now()));

        // Fallo 1: reencola sin descartar y no detiene aún
        listener.handleDeadLetter(msg, channel, 10L, RabbitMQConfig.Q_CMD_EMAIL_DLQ);
        verify(channel).basicNack(10L, false, true);
        verify(channel, never()).basicAck(10L, false);
        assertEquals(1, listener.getConsecutiveFailures());

        // Intento 2 exitoso: recupera, resetea contador y hace ACK
        listener.handleDeadLetter(msg, channel, 11L, RabbitMQConfig.Q_CMD_EMAIL_DLQ);
        verify(channel).basicAck(11L, false);
        assertEquals(0, listener.getConsecutiveFailures());
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleDeadLetterRequeuesAndStopsContainerWhenMaxConsecutiveFailuresReached() throws Exception {
        DlqAuditService auditService = mock(DlqAuditService.class);
        when(auditService.recordFromDlqMessage(anyString(), any()))
                .thenThrow(new IllegalStateException("Persistent audit outage"));

        RabbitListenerEndpointRegistry registry = mock(RabbitListenerEndpointRegistry.class);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        when(container.isRunning()).thenReturn(true);
        when(registry.getListenerContainer(DlqCommandListener.LISTENER_ID)).thenReturn(container);

        ObjectProvider<RabbitListenerEndpointRegistry> registryProvider = mock(ObjectProvider.class);
        when(registryProvider.getIfAvailable()).thenReturn(registry);

        DlqCommandListener listener = new DlqCommandListener(auditService, registryProvider, 2);
        Channel channel = mock(Channel.class);
        Message msg = new Message("{}".getBytes(StandardCharsets.UTF_8), new MessageProperties());

        listener.handleDeadLetter(msg, channel, 20L, RabbitMQConfig.Q_CMD_QUOTE_DLQ);
        verify(container, never()).stop();

        listener.handleDeadLetter(msg, channel, 21L, RabbitMQConfig.Q_CMD_QUOTE_DLQ);
        verify(channel).basicNack(20L, false, true);
        verify(channel).basicNack(21L, false, true);
        verify(channel, never()).basicNack(20L, false, false);
        verify(channel, never()).basicNack(21L, false, false);
        await().untilAsserted(() -> verify(container, times(1)).stop());
    }
}
