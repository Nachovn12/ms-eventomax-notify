package cl.duoc.eventomax.notify.config;

import org.springframework.context.annotation.Configuration;

/**
 * Fuente centralizada de nombres y constantes de la topología RabbitMQ.
 * <p>
 * Los beans {@code Queue}, {@code Exchange} y {@code Binding} se declaran en clases
 * de configuración separadas ({@link RabbitQueueConfiguration},
 * {@link RabbitExchangeConfiguration} y {@link RabbitBindingConfiguration}).
 */
@Configuration
public class RabbitMQConfig {

    // --- Exchange names ---
    public static final String CMD_DIRECT_EXCHANGE = "cmd.direct";
    public static final String CMD_TOPIC_EXCHANGE = "cmd.topic";
    public static final String CMD_DEAD_DLX_EXCHANGE = "cmd.dead.dlx";

    // --- Queue names ---
    public static final String Q_CMD_EMAIL = "q.cmd.email";
    public static final String Q_CMD_EMAIL_DLQ = "q.cmd.email.dlq";

    // --- Routing keys ---
    public static final String RK_EMAIL_SEND = "email.send";
    public static final String RK_EMAIL_TOPIC = "email.*";
    public static final String RK_EMAIL_DLQ = "q.cmd.email.dlq";

    public static final String Q_CMD_CREW = "q.cmd.crew";
    public static final String Q_CMD_CREW_DLQ = "q.cmd.crew.dlq";

    public static final String RK_CREW_TICKET = "crew.ticket";
    public static final String RK_CREW_TOPIC = "crew.#";
    public static final String RK_CREW_DLQ = "q.cmd.crew.dlq";

    public static final String Q_CMD_QUOTE = "q.cmd.quote";
    public static final String Q_CMD_QUOTE_DLQ = "q.cmd.quote.dlq";

    public static final String RK_QUOTE_GEN = "quote.gen";
    public static final String RK_QUOTE_TOPIC = "quote.*";
    public static final String RK_QUOTE_DLQ = "q.cmd.quote.dlq";
}
