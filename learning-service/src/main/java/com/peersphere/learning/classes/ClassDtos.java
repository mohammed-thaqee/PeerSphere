package com.peersphere.learning.classes;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class ClassDtos {

    private ClassDtos() {
    }

    public record CreateClassRequest(
            @NotNull UUID subjectId,
            @Size(max = 100) String topic,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 5000) String description,
            @Size(max = 1000) String prerequisites,
            @NotNull @Min(1) @Max(500) Integer capacity,
            @NotNull Instant startsAt,
            @NotNull @Min(15) @Max(480) Integer durationMinutes,
            @NotNull @Size(max = 500) @Pattern(regexp = "https://\\S+") String meetingLink,
            @Size(max = 10) Set<@NotNull @Size(max = 500) @Pattern(regexp = "https?://\\S+") String> resources) {
    }

    public record ClassSummary(
            UUID id, UUID instructorId, UUID subjectId, String topic, String title,
            Instant startsAt, int durationMinutes, int capacity, int enrolledCount, ClassStatus status) {

        static ClassSummary from(ClassSession c) {
            return new ClassSummary(c.getId(), c.getInstructorId(), c.getSubjectId(), c.getTopic(), c.getTitle(),
                    c.getStartsAt(), c.getDurationMinutes(), c.getCapacity(), c.getEnrolledCount(), c.getStatus());
        }
    }

    /** meetingLink is null unless the caller is the instructor or is enrolled. */
    public record ClassDetail(
            ClassSummary session, String description, String prerequisites, Set<String> resources,
            boolean enrolled, String meetingLink) {
    }

    public record EnrollmentResponse(UUID userId, Instant enrolledAt) {
    }
}
