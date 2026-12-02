package com.peersphere.contribution.volunteering;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class VolunteeringDtos {

    private VolunteeringDtos() {
    }

    public record CreateOpportunityRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 5000) String description,
            @Size(max = 300) String location,
            @NotNull Instant startsAt,
            @NotNull @Min(30) @Max(720) Integer durationMinutes,
            @NotNull @Min(1) @Max(500) Integer capacity) {
    }

    public record SubmitRequest(@NotNull @Min(15) @Max(720) Integer minutes, @Size(max = 1000) String note) {
    }

    /** approvedMinutes may be lower than the claim; if omitted the claim is approved in full. */
    public record ApproveRequest(@Min(1) @Max(720) Integer approvedMinutes, @Size(max = 1000) String comment) {
    }

    public record RejectRequest(@NotBlank @Size(max = 1000) String comment) {
    }

    public record OpportunitySummary(UUID id, UUID creatorId, String title, String location, Instant startsAt,
                                     int durationMinutes, int capacity, int registeredCount,
                                     OpportunityStatus status) {
        static OpportunitySummary from(Opportunity o) {
            return new OpportunitySummary(o.getId(), o.getCreatorId(), o.getTitle(), o.getLocation(), o.getStartsAt(),
                    o.getDurationMinutes(), o.getCapacity(), o.getRegisteredCount(), o.getStatus());
        }
    }

    public record RegistrationResponse(UUID id, UUID opportunityId, UUID userId, RegistrationStatus status,
                                       Integer claimedMinutes, String studentNote, Integer approvedMinutes,
                                       String reviewComment, Instant submittedAt, Instant reviewedAt) {
        static RegistrationResponse from(Registration r) {
            return new RegistrationResponse(r.getId(), r.getOpportunityId(), r.getUserId(), r.getStatus(),
                    r.getClaimedMinutes(), r.getStudentNote(), r.getApprovedMinutes(), r.getReviewComment(),
                    r.getSubmittedAt(), r.getReviewedAt());
        }
    }

    /** myRegistration is null if the caller has not registered. */
    public record OpportunityDetail(OpportunitySummary opportunity, String description,
                                    RegistrationResponse myRegistration) {
    }
}
