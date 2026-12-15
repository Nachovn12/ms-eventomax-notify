package cl.duoc.eventomax.notify.config;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declaración de exchanges RabbitMQ (direct, topic y dead-letter) para ms-eventomax-notify.
 */
@Configuration
public class RabbitExchangeConfiguration {

    @Bean
    public DirectExchange cmdDirectExchange() {
        return new DirectExchange(RabbitMQConfig.CMD_DIRECT_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange cmdTopicExchange() {
        return new TopicExchange(RabbitMQConfig.CMD_TOPIC_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange cmdDeadDlxExchange() {
        return new DirectExchange(RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE, true, false);
    }
}
