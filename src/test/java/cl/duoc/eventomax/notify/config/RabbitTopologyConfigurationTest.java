package cl.duoc.eventomax.notify.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitTopologyConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    RabbitMQConfig.class,
                    RabbitQueueConfiguration.class,
                    RabbitExchangeConfiguration.class,
                    RabbitBindingConfiguration.class
            );

    @Test
    void separatesQueueExchangeAndBindingBeansWithoutConflicts() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBeansOfType(Queue.class)).hasSize(6);
            assertThat(context.getBeansOfType(DirectExchange.class)).hasSize(2);
            assertThat(context.getBeansOfType(TopicExchange.class)).hasSize(1);
            assertThat(context.getBeansOfType(Binding.class)).hasSize(9);

            Queue emailQueue = context.getBean("qCmdEmail", Queue.class);
            assertThat(emailQueue.getName()).isEqualTo(RabbitMQConfig.Q_CMD_EMAIL);
            assertThat(emailQueue.isDurable()).isTrue();
            assertThat(emailQueue.getArguments())
                    .containsEntry("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.RK_EMAIL_DLQ);

            Queue crewQueue = context.getBean("qCmdCrew", Queue.class);
            assertThat(crewQueue.getName()).isEqualTo(RabbitMQConfig.Q_CMD_CREW);
            assertThat(crewQueue.getArguments())
                    .containsEntry("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.RK_CREW_DLQ);

            Queue quoteQueue = context.getBean("qCmdQuote", Queue.class);
            assertThat(quoteQueue.getName()).isEqualTo(RabbitMQConfig.Q_CMD_QUOTE);
            assertThat(quoteQueue.getArguments())
                    .containsEntry("x-dead-letter-exchange", RabbitMQConfig.CMD_DEAD_DLX_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", RabbitMQConfig.RK_QUOTE_DLQ);

            assertThat(context.getBean("bindingDirectEmail", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_EMAIL_SEND);
            assertThat(context.getBean("bindingTopicEmail", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_EMAIL_TOPIC);
            assertThat(context.getBean("bindingDlqEmail", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_EMAIL_DLQ);
            assertThat(context.getBean("bindingDirectCrew", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_CREW_TICKET);
            assertThat(context.getBean("bindingTopicCrew", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_CREW_TOPIC);
            assertThat(context.getBean("bindingDlqCrew", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_CREW_DLQ);
            assertThat(context.getBean("bindingDirectQuote", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_QUOTE_GEN);
            assertThat(context.getBean("bindingTopicQuote", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_QUOTE_TOPIC);
            assertThat(context.getBean("bindingDlqQuote", Binding.class).getRoutingKey())
                    .isEqualTo(RabbitMQConfig.RK_QUOTE_DLQ);
        });
    }
}
