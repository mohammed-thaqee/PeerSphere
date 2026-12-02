package com.peersphere.contribution.ledger;

import java.time.Instant;
import java.util.UUID;

/**
 * One contribution to record.
 *
 * @param eventId   unique per message; a redelivery carries the same id
 * @param sourceId  the answer, class, mentorship, event or volunteering registration concerned
 * @param minutes   verified volunteering minutes (only for VolunteeringApproved)
 */
public record Award(UUID eventId, String eventType, UUID userId, UUID sourceId, Instant occurredAt,
                    Integer minutes) {
}
