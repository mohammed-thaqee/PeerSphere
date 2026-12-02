package com.peersphere.contribution.messaging;

import com.peersphere.contribution.ledger.EventTypes;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Created in RabbitMQ when the first connection is made. A message that fails every retry is
 * rejected and RabbitMQ moves it to the dead-letter queue, where it can be inspected and replayed.
 */
@Configuration
public class RabbitConfig {

    @Bean
    Declarables contributionTopology() {
        TopicExchange events = ExchangeBuilder.topicExchange(Topology.EXCHANGE).durable(true).build();
        DirectExchange deadLetters = ExchangeBuilder.directExchange(Topology.DEAD_LETTER_EXCHANGE).durable(true).build();
        Queue queue = QueueBuilder.durable(Topology.QUEUE)
                .deadLetterExchange(Topology.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(Topology.DEAD_LETTER_QUEUE)
                .build();
        Queue deadLetterQueue = QueueBuilder.durable(Topology.DEAD_LETTER_QUEUE).build();

        List<Declarable> all = new ArrayList<>(List.of(events, deadLetters, queue, deadLetterQueue));
        for (String type : List.of(EventTypes.ANSWER_ACCEPTED, EventTypes.CLASS_COMPLETED,
                EventTypes.MENTORSHIP_COMPLETED, EventTypes.COMMUNITY_EVENT_COMPLETED)) {
            all.add(BindingBuilder.bind(queue).to(events).with(type));
        }
        all.add(BindingBuilder.bind(deadLetterQueue).to(deadLetters).with(Topology.DEAD_LETTER_QUEUE));
        return new Declarables(all);
    }
}
