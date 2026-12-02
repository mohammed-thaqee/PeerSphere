package com.peersphere.contribution.volunteering;

import com.peersphere.contribution.volunteering.VolunteeringDtos.CreateOpportunityRequest;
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
@Table(name = "volunteering_opportunities")
public class Opportunity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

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

    @Column(nullable = false)
    private int capacity;

    @Column(name = "registered_count", nullable = false)
    private int registeredCount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private OpportunityStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Opportunity() {
    }

    public Opportunity(UUID creatorId, CreateOpportunityRequest r, Instant now) {
        this.creatorId = creatorId;
        this.title = r.title().strip();
        this.description = r.description();
        this.location = r.location();
        this.startsAt = r.startsAt();
        this.durationMinutes = r.durationMinutes();
        this.capacity = r.capacity();
        this.status = OpportunityStatus.OPEN;
        this.createdAt = now;
    }

    public boolean hasStarted(Instant now) { return !now.isBefore(startsAt); }
    public boolean isFull() { return registeredCount >= capacity; }
    public void seatTaken() { registeredCount++; }
    public void seatReleased() { registeredCount--; }
    public void cancel() { status = OpportunityStatus.CANCELLED; }

    public UUID getId() { return id; }
    public UUID getCreatorId() { return creatorId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public Instant getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public int getCapacity() { return capacity; }
    public int getRegisteredCount() { return registeredCount; }
    public OpportunityStatus getStatus() { return status; }
}
