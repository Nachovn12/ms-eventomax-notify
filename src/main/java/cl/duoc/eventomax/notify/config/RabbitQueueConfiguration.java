package cl.duoc.eventomax.notify.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declaración de colas RabbitMQ (negocio y DLQ) para ms-eventomax-notify.
 */
@Configuration
public class RabbitQueueConfiguration {

    @Bean
    public Queue qCmdEmail() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_EMAIL)
                .withArgument("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConfig.RK_EMAIL_DLQ)
                .build();
    }

    @Bean
    public Queue qCmdEmailDlq() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_EMAIL_DLQ).build();
    }

    @Bean
    public Queue qCmdCrew() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_CREW)
                .withArgument("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConfig.RK_CREW_DLQ)
                .build();
    }

    @Bean
    public Queue qCmdCrewDlq() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_CREW_DLQ).build();
    }

    @Bean
    public Queue qCmdQuote() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_QUOTE)
                .withArgument("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConfig.RK_QUOTE_DLQ)
                .build();
    }

    @Bean
    public Queue qCmdQuoteDlq() {
        return QueueBuilder.durable(RabbitMQConfig.Q_CMD_QUOTE_DLQ).build();
    }
}
