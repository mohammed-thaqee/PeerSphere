package com.peersphere.learning.classes;

import com.peersphere.learning.classes.ClassDtos.CreateClassRequest;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "class_sessions")
public class ClassSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "instructor_id", nullable = false)
    private UUID instructorId;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(length = 100)
    private String topic;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 5000)
    private String description;

    @Column(length = 1000)
    private String prerequisites;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "enrolled_count", nullable = false)
    private int enrolledCount;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "meeting_link", nullable = false, length = 500)
    private String meetingLink;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ClassStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ElementCollection
    @CollectionTable(name = "class_resources", joinColumns = @JoinColumn(name = "class_id"))
    @Column(name = "url", nullable = false, length = 500)
    private Set<String> resources = new HashSet<>();

    protected ClassSession() {
    }

    public ClassSession(UUID instructorId, CreateClassRequest r, Instant now) {
        this.instructorId = instructorId;
        this.subjectId = r.subjectId();
        this.topic = r.topic();
        this.title = r.title().strip();
        this.description = r.description();
        this.prerequisites = r.prerequisites();
        this.capacity = r.capacity();
        this.startsAt = r.startsAt();
        this.durationMinutes = r.durationMinutes();
        this.meetingLink = r.meetingLink();
        if (r.resources() != null) {
            this.resources.addAll(r.resources());
        }
        this.status = ClassStatus.SCHEDULED;
        this.createdAt = now;
    }

    public boolean hasStarted(Instant now) { return !now.isBefore(startsAt); }
    public boolean isFull() { return enrolledCount >= capacity; }
    public Instant endsAt() { return startsAt.plusSeconds(durationMinutes * 60L); }
    public void seatTaken() { enrolledCount++; }
    public void seatReleased() { enrolledCount--; }
    public void complete() { status = ClassStatus.COMPLETED; }
    public void cancel() { status = ClassStatus.CANCELLED; }

    public UUID getId() { return id; }
    public UUID getInstructorId() { return instructorId; }
    public UUID getSubjectId() { return subjectId; }
    public String getTopic() { return topic; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPrerequisites() { return prerequisites; }
    public int getCapacity() { return capacity; }
    public int getEnrolledCount() { return enrolledCount; }
    public Instant getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getMeetingLink() { return meetingLink; }
    public ClassStatus getStatus() { return status; }
    public Set<String> getResources() { return resources; }
}
