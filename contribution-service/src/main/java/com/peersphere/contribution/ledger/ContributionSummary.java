package com.peersphere.contribution.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "contribution_summaries")
public class ContributionSummary {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "total_points", nullable = false)
    private int totalPoints;

    @Column(name = "accepted_answers", nullable = false)
    private int acceptedAnswers;

    @Column(name = "classes_conducted", nullable = false)
    private int classesConducted;

    @Column(name = "mentorships_completed", nullable = false)
    private int mentorshipsCompleted;

    @Column(name = "events_organized", nullable = false)
    private int eventsOrganized;

    @Column(name = "volunteering_minutes", nullable = false)
    private int volunteeringMinutes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ContributionSummary() {
    }

    public ContributionSummary(UUID userId, Instant now) {
        this.userId = userId;
        this.updatedAt = now;
    }

    /** Only rewarded activities are counted. */
    public void apply(String eventType, int points, int volunteerMinutes, Instant now) {
        totalPoints += points;
        switch (eventType) {
            case EventTypes.ANSWER_ACCEPTED -> acceptedAnswers++;
            case EventTypes.CLASS_COMPLETED -> classesConducted++;
            case EventTypes.MENTORSHIP_COMPLETED -> mentorshipsCompleted++;
            case EventTypes.COMMUNITY_EVENT_COMPLETED -> eventsOrganized++;
            case EventTypes.VOLUNTEERING_APPROVED -> volunteeringMinutes += volunteerMinutes;
            default -> { }
        }
        updatedAt = now;
    }

    public UUID getUserId() { return userId; }
    public int getTotalPoints() { return totalPoints; }
    public int getAcceptedAnswers() { return acceptedAnswers; }
    public int getClassesConducted() { return classesConducted; }
    public int getMentorshipsCompleted() { return mentorshipsCompleted; }
    public int getEventsOrganized() { return eventsOrganized; }
    public int getVolunteeringMinutes() { return volunteeringMinutes; }
}
