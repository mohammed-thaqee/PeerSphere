package com.peersphere.contribution.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(nullable = false)
    private int points;

    @Column(name = "volunteer_minutes")
    private Integer volunteerMinutes;

    @Column(length = 200)
    private String note;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(UUID userId, String eventType, UUID sourceId, UUID eventId, int points,
                       Integer volunteerMinutes, String note, Instant occurredAt, Instant now) {
        this.userId = userId;
        this.eventType = eventType;
        this.sourceId = sourceId;
        this.eventId = eventId;
        this.points = points;
        this.volunteerMinutes = volunteerMinutes;
        this.note = note;
        this.occurredAt = occurredAt;
        this.createdAt = now;
    }

    public UUID getUserId() { return userId; }
    public String getEventType() { return eventType; }
    public UUID getSourceId() { return sourceId; }
    public int getPoints() { return points; }
    public Integer getVolunteerMinutes() { return volunteerMinutes; }
    public String getNote() { return note; }
    public Instant getOccurredAt() { return occurredAt; }
}
