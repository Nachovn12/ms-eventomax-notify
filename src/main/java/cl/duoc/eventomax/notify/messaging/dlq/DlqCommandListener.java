package cl.duoc.eventomax.notify.messaging.dlq;

import cl.duoc.eventomax.notify.config.RabbitMQConfig;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Consumidor controlado de DLQs para registro de mensajes no entregados (IE8).
 * <p>
 * Permanece deshabilitado por defecto ({@code eventomax.notify.dlq-audit.auto-consume=false})
 * para no drenar colas de diagnóstico sin autorización. Cuando se habilita, solo confirma
 * {@code basicAck} después de registrar exitosamente la metadata segura del mensaje.
 */
@Component
public class DlqCommandListener {

    private static final Logger log = LoggerFactory.getLogger(DlqCommandListener.class);

    private final DlqAuditService dlqAuditService;

    public DlqCommandListener(DlqAuditService dlqAuditService) {
        this.dlqAuditService = dlqAuditService;
    }

    @RabbitListener(
            id = "dlqAuditListener",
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
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("Error al registrar mensaje desde DLQ '{}'; rechazando sin requeue para evitar ciclo infinito",
                    DlqAuditService.sanitize(consumerQueue), e);
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ioEx) {
                log.error("Error enviando basicNack tras fallo de registro DLQ", ioEx);
            }
        }
    }
}
