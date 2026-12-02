package com.peersphere.contribution.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class EventListener {

    private final EventProcessor processor;

    public EventListener(EventProcessor processor) {
        this.processor = processor;
    }

    @RabbitListener(queues = Topology.QUEUE)
    public void onMessage(Message message) {
        processor.handle(new String(message.getBody(), StandardCharsets.UTF_8));
    }
}
