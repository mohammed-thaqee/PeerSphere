package com.peersphere.contribution.volunteering;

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
@Table(name = "volunteering_registrations")
public class Registration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "opportunity_id", nullable = false)
    private UUID opportunityId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private RegistrationStatus status;

    @Column(name = "claimed_minutes")
    private Integer claimedMinutes;

    @Column(name = "student_note", length = 1000)
    private String studentNote;

    @Column(name = "approved_minutes")
    private Integer approvedMinutes;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected Registration() {
    }

    public Registration(UUID opportunityId, UUID userId, Instant now) {
        this.opportunityId = opportunityId;
        this.userId = userId;
        this.status = RegistrationStatus.REGISTERED;
        this.registeredAt = now;
    }

    public void submit(int minutes, String note, Instant now) {
        status = RegistrationStatus.SUBMITTED;
        claimedMinutes = minutes;
        studentNote = note;
        submittedAt = now;
    }

    public void approve(UUID reviewer, int minutes, String comment, Instant now) {
        status = RegistrationStatus.APPROVED;
        reviewerId = reviewer;
        approvedMinutes = minutes;
        reviewComment = comment;
        reviewedAt = now;
    }

    public void reject(UUID reviewer, String comment, Instant now) {
        status = RegistrationStatus.REJECTED;
        reviewerId = reviewer;
        reviewComment = comment;
        reviewedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getOpportunityId() { return opportunityId; }
    public UUID getUserId() { return userId; }
    public RegistrationStatus getStatus() { return status; }
    public Integer getClaimedMinutes() { return claimedMinutes; }
    public String getStudentNote() { return studentNote; }
    public Integer getApprovedMinutes() { return approvedMinutes; }
    public String getReviewComment() { return reviewComment; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
}
