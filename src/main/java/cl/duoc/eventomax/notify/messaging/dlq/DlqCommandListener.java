package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Consumidor controlado de DLQs para registro de mensajes no entregados (IE8).
 * <p>
 * Permanece deshabilitado por defecto ({@code eventomax.notify.dlq-audit.auto-consume=false})
 * para no drenar colas de diagnóstico sin autorización. Cuando se habilita, solo confirma
 * {@code basicAck} después de registrar exitosamente la metadata segura del mensaje.
 * <p>
 * Si falla el registro de auditoría, nunca descarta el mensaje original ({@code requeue=true})
 * y aplica una estrategia acotada de recuperación deteniendo el listener tras superar el límite
 * de fallos consecutivos para evitar ciclos infinitos de reencolado.
 */
@Component
public class DlqCommandListener {

    public static final String LISTENER_ID = "dlqAuditListener";
    private static final Logger log = LoggerFactory.getLogger(DlqCommandListener.class);

    private final DlqAuditService dlqAuditService;
    private final ObjectProvider<RabbitListenerEndpointRegistry> registryProvider;
    private final int maxConsecutiveFailures;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);

    @Autowired
    public DlqCommandListener(
            DlqAuditService dlqAuditService,
            ObjectProvider<RabbitListenerEndpointRegistry> registryProvider,
            @Value("${eventomax.notify.dlq-audit.max-consecutive-failures:2}") int maxConsecutiveFailures) {
        this.dlqAuditService = dlqAuditService;
        this.registryProvider = registryProvider;
        this.maxConsecutiveFailures = Math.max(1, maxConsecutiveFailures);
    }

    @RabbitListener(
            id = LISTENER_ID,
            queues = {
                    RabbitMQConfig.Q_CMD_EMAIL_DLQ,
                    RabbitMQConfig.Q_CMD_CREW_DLQ,
                    RabbitMQConfig.Q_CMD_QUOTE_DLQ
            },
            ackMode = "MANUAL",
            autoStartup = "${eventomax.notify.dlq-audit.auto-consume:false}"
    )
    public void handleDeadLetter(Message message,
                                 Channel channel,
                                 @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                 @Header(AmqpHeaders.CONSUMER_QUEUE) String consumerQueue) {
        try {
            dlqAuditService.recordFromDlqMessage(consumerQueue, message);
            consecutiveFailures.set(0);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            int failures = consecutiveFailures.incrementAndGet();
            String safeQueue = DlqAuditService.sanitize(consumerQueue);
            String safeMsgId = (message != null && message.getMessageProperties() != null)
                    ? DlqAuditService.sanitize(message.getMessageProperties().getMessageId())
                    : "UNKNOWN";
            log.error("[DLQ_AUDIT_FALLBACK] dlq={}, deliveryTag={}, messageId={}, failures={}/{}, errorType={}",
                    safeQueue, deliveryTag, safeMsgId, failures, maxConsecutiveFailures, e.getClass().getSimpleName());

            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (IOException ioEx) {
                log.error("[DLQ_AUDIT_FALLBACK] Error enviando basicNack(requeue=true) en dlq={}", safeQueue, ioEx);
            }

            if (failures >= maxConsecutiveFailures) {
                stopListenerContainerAsync(safeQueue, failures);
            }
        }
    }

    private void stopListenerContainerAsync(String safeQueue, int failures) {
        RabbitListenerEndpointRegistry registry = registryProvider.getIfAvailable();
        if (registry == null) {
            return;
        }
        MessageListenerContainer container = registry.getListenerContainer(LISTENER_ID);
        if (container != null && container.isRunning()) {
            log.warn("[DLQ_AUDIT_FALLBACK] Deteniendo listener '{}' tras {} fallos consecutivos en dlq={} para preservar mensajes sin ciclos infinitos",
                    LISTENER_ID, failures, safeQueue);
            CompletableFuture.runAsync(container::stop);
        }
    }

    public void resetFailureCounter() {
        consecutiveFailures.set(0);
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }
}
