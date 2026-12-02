package com.peersphere.community.event;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Declares the exchange and the Contribution Service's queue, so events are kept even if that service
 * has never run. The queue settings must match the Contribution Service exactly or RabbitMQ refuses them.
 */
@Configuration
public class EventTopology {

    public static final String EXCHANGE = "peersphere.events";
    public static final String QUEUE = "contribution.events";
    private static final String DEAD_LETTER_EXCHANGE = "peersphere.events.dlx";
    private static final String DEAD_LETTER_QUEUE = "contribution.events.dlq";

    @Bean
    Declarables eventTopologyDeclarables() {
        TopicExchange events = ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
        Queue queue = QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
        List<Declarable> all = new ArrayList<>(List.of(events, queue));
        for (String type : List.of("AnswerAccepted", "ClassCompleted", "MentorshipCompleted",
                "CommunityEventCompleted")) {
            all.add(BindingBuilder.bind(queue).to(events).with(type));
        }
        return new Declarables(all);
    }
}
