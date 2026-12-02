package com.peersphere.community.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stores an event in the same transaction as the change that caused it, so neither can be saved
 * without the other. A publisher that sends these rows to RabbitMQ comes with the Contribution Service.
 */
@Component
public class EventRecorder {

    private final OutboxRepository outbox;
    private final JsonMapper json;
    private final Clock clock;

    public EventRecorder(OutboxRepository outbox, JsonMapper json, Clock clock) {
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    /**
     * @param type        event name, for example AnswerAccepted
     * @param aggregateId the answer or class concerned; each can raise a given event only once
     * @param userId      the user who earned the contribution
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String type, UUID aggregateId, UUID userId, Map<String, Object> details) {
        UUID eventId = UUID.randomUUID();
        Instant now = clock.instant();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId.toString());
        payload.put("type", type);
        payload.put("occurredAt", now.toString());
        payload.put("userId", userId.toString());
        payload.put("sourceId", aggregateId.toString());
        payload.putAll(details);
        outbox.save(new OutboxEvent(eventId, type, aggregateId, json.writeValueAsString(payload), now));
    }
}
