package com.peersphere.community.mentorship;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class MentorshipDtos {

    private MentorshipDtos() {
    }

    public record CreateRequest(@NotNull UUID mentorId, @NotBlank @Size(max = 1000) String message) {
    }

    public record RequestResponse(UUID id, UUID menteeId, UUID mentorId, String message,
                                  MentorshipStatus status, Instant createdAt, Instant updatedAt) {
        static RequestResponse from(MentorshipRequest r) {
            return new RequestResponse(r.getId(), r.getMenteeId(), r.getMentorId(), r.getMessage(),
                    r.getStatus(), r.getCreatedAt(), r.getUpdatedAt());
        }
    }
}
