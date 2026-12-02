package com.peersphere.community.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

/**
 * Sends saved events to RabbitMQ. An event is marked as sent only after RabbitMQ confirms it. If this
 * service stops between the confirmation and the update, the event is sent again; the Contribution
 * Service ignores repeats.
 */
@Component
@ConditionalOnProperty(name = "peersphere.events.relay-enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outbox;
    private final RabbitTemplate rabbit;
    private final Clock clock;
    private boolean brokerDown;

    public OutboxRelay(OutboxRepository outbox, RabbitTemplate rabbit, Clock clock) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${peersphere.events.relay-interval:PT2S}")
    @Transactional
    public void relay() {
        List<OutboxEvent> pending = outbox.findTop20ByPublishedAtIsNullOrderByOccurredAtAsc();
        for (OutboxEvent event : pending) {
            try {
                send(event);
            } catch (AmqpException e) {
                if (!brokerDown) {
                    log.warn("Cannot send events to RabbitMQ; they will be retried: {}", e.getMessage());
                    brokerDown = true;
                }
                return;
            }
            if (brokerDown) {
                log.info("RabbitMQ is reachable again");
                brokerDown = false;
            }
            event.markPublished(clock.instant());
        }
    }

    private void send(OutboxEvent event) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setMessageId(event.getId().toString());
        properties.setType(event.getEventType());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), properties);
        rabbit.invoke(operations -> {
            operations.send(EventTopology.EXCHANGE, event.getEventType(), message);
            operations.waitForConfirmsOrDie(5000);
            return Boolean.TRUE;
        });
    }
}
