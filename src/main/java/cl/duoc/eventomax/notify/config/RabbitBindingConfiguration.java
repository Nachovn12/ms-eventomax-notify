package cl.duoc.eventomax.notify.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declaración de bindings RabbitMQ inyectando los beans de {@link RabbitQueueConfiguration}
 * y {@link RabbitExchangeConfiguration}.
 */
@Configuration
public class RabbitBindingConfiguration {

    @Bean
    public Binding bindingDirectEmail(
            @Qualifier("qCmdEmail") Queue qCmdEmail,
            @Qualifier("cmdDirectExchange") DirectExchange cmdDirectExchange) {
        return BindingBuilder.bind(qCmdEmail)
                .to(cmdDirectExchange)
                .with(RabbitMQConfig.RK_EMAIL_SEND);
    }

    @Bean
    public Binding bindingTopicEmail(
            @Qualifier("qCmdEmail") Queue qCmdEmail,
            @Qualifier("cmdTopicExchange") TopicExchange cmdTopicExchange) {
        return BindingBuilder.bind(qCmdEmail)
                .to(cmdTopicExchange)
                .with(RabbitMQConfig.RK_EMAIL_TOPIC);
    }

    @Bean
    public Binding bindingDlqEmail(
            @Qualifier("qCmdEmailDlq") Queue qCmdEmailDlq,
            @Qualifier("cmdDeadDlxExchange") DirectExchange cmdDeadDlxExchange) {
        return BindingBuilder.bind(qCmdEmailDlq)
                .to(cmdDeadDlxExchange)
                .with(RabbitMQConfig.RK_EMAIL_DLQ);
    }

    @Bean
    public Binding bindingDirectCrew(
            @Qualifier("qCmdCrew") Queue qCmdCrew,
            @Qualifier("cmdDirectExchange") DirectExchange cmdDirectExchange) {
        return BindingBuilder.bind(qCmdCrew)
                .to(cmdDirectExchange)
                .with(RabbitMQConfig.RK_CREW_TICKET);
    }

    @Bean
    public Binding bindingTopicCrew(
            @Qualifier("qCmdCrew") Queue qCmdCrew,
            @Qualifier("cmdTopicExchange") TopicExchange cmdTopicExchange) {
        return BindingBuilder.bind(qCmdCrew)
                .to(cmdTopicExchange)
                .with(RabbitMQConfig.RK_CREW_TOPIC);
    }

    @Bean
    public Binding bindingDlqCrew(
            @Qualifier("qCmdCrewDlq") Queue qCmdCrewDlq,
            @Qualifier("cmdDeadDlxExchange") DirectExchange cmdDeadDlxExchange) {
        return BindingBuilder.bind(qCmdCrewDlq)
                .to(cmdDeadDlxExchange)
                .with(RabbitMQConfig.RK_CREW_DLQ);
    }

    @Bean
    public Binding bindingDirectQuote(
            @Qualifier("qCmdQuote") Queue qCmdQuote,
            @Qualifier("cmdDirectExchange") DirectExchange cmdDirectExchange) {
        return BindingBuilder.bind(qCmdQuote)
                .to(cmdDirectExchange)
                .with(RabbitMQConfig.RK_QUOTE_GEN);
    }

    @Bean
    public Binding bindingTopicQuote(
            @Qualifier("qCmdQuote") Queue qCmdQuote,
            @Qualifier("cmdTopicExchange") TopicExchange cmdTopicExchange) {
        return BindingBuilder.bind(qCmdQuote)
                .to(cmdTopicExchange)
                .with(RabbitMQConfig.RK_QUOTE_TOPIC);
    }

    @Bean
    public Binding bindingDlqQuote(
            @Qualifier("qCmdQuoteDlq") Queue qCmdQuoteDlq,
            @Qualifier("cmdDeadDlxExchange") DirectExchange cmdDeadDlxExchange) {
        return BindingBuilder.bind(qCmdQuoteDlq)
                .to(cmdDeadDlxExchange)
                .with(RabbitMQConfig.RK_QUOTE_DLQ);
    }
}
