package com.peersphere.contribution.messaging;

import com.peersphere.contribution.ledger.Award;
import com.peersphere.contribution.ledger.ContributionService;
import com.peersphere.contribution.ledger.EventTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Turns an event message into a contribution. Kept separate from the listener so it can be tested without RabbitMQ. */
@Component
public class EventProcessor {

    private static final Logger log = LoggerFactory.getLogger(EventProcessor.class);

    private static final Set<String> HANDLED = Set.of(EventTypes.ANSWER_ACCEPTED, EventTypes.CLASS_COMPLETED,
            EventTypes.MENTORSHIP_COMPLETED, EventTypes.COMMUNITY_EVENT_COMPLETED);

    private final ContributionService contributions;
    private final JsonMapper json;

    public EventProcessor(ContributionService contributions, JsonMapper json) {
        this.contributions = contributions;
        this.json = json;
    }

    /**
     * @throws AmqpRejectAndDontRequeueException if the message cannot be understood; it is sent to the dead-letter queue
     */
    public void handle(String body) {
        Award award = parse(body);
        if (award == null) {
            return;
        }
        ContributionService.Outcome outcome = contributions.award(award);
        log.info("Event {} ({}) for user {}: {}", award.eventId(), award.eventType(), award.userId(), outcome);
    }

    private Award parse(String body) {
        try {
            Map<?, ?> fields = json.readValue(body, Map.class);
            String type = text(fields, "type");
            if (!HANDLED.contains(type)) {
                log.warn("Ignoring event of unknown type {}", type);
                return null;
            }
            return new Award(UUID.fromString(text(fields, "eventId")), type, UUID.fromString(text(fields, "userId")),
                    UUID.fromString(text(fields, "sourceId")), Instant.parse(text(fields, "occurredAt")), null);
        } catch (RuntimeException e) {
            throw new AmqpRejectAndDontRequeueException("Malformed event message", e);
        }
    }

    private static String text(Map<?, ?> fields, String name) {
        Object value = fields.get(name);
        if (value == null) {
            throw new IllegalArgumentException("Missing field " + name);
        }
        return value.toString();
    }
}
