package com.peersphere.community.activity;

import com.peersphere.community.activity.ActivityDtos.CreateEventRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "community_events")
public class CommunityEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "community_id", nullable = false)
    private UUID communityId;

    @Column(name = "organizer_id", nullable = false)
    private UUID organizerId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 5000)
    private String description;

    @Column(length = 300)
    private String location;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private EventStatus status;

    @Column(name = "rsvp_count", nullable = false)
    private int rsvpCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CommunityEvent() {
    }

    public CommunityEvent(UUID communityId, UUID organizerId, CreateEventRequest r, Instant now) {
        this.communityId = communityId;
        this.organizerId = organizerId;
        this.title = r.title().strip();
        this.description = r.description();
        this.location = r.location();
        this.startsAt = r.startsAt();
        this.durationMinutes = r.durationMinutes();
        this.status = EventStatus.SCHEDULED;
        this.createdAt = now;
    }

    public boolean hasStarted(Instant now) { return !now.isBefore(startsAt); }
    public Instant endsAt() { return startsAt.plusSeconds(durationMinutes * 60L); }
    public void rsvpAdded() { rsvpCount++; }
    public void rsvpRemoved() { rsvpCount--; }
    public void complete() { status = EventStatus.COMPLETED; }
    public void cancel() { status = EventStatus.CANCELLED; }

    public UUID getId() { return id; }
    public UUID getCommunityId() { return communityId; }
    public UUID getOrganizerId() { return organizerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public Instant getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public EventStatus getStatus() { return status; }
    public int getRsvpCount() { return rsvpCount; }
}
