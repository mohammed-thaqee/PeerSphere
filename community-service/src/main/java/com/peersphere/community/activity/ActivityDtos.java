package com.peersphere.community.activity;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ActivityDtos {

    private ActivityDtos() {
    }

    public record CreateEventRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 5000) String description,
            @Size(max = 300) String location,
            @NotNull Instant startsAt,
            @NotNull @Min(15) @Max(1440) Integer durationMinutes) {
    }

    public record EventSummary(UUID id, UUID communityId, UUID organizerId, String title, Instant startsAt,
                               int durationMinutes, int rsvpCount, EventStatus status) {
        static EventSummary from(CommunityEvent e) {
            return new EventSummary(e.getId(), e.getCommunityId(), e.getOrganizerId(), e.getTitle(),
                    e.getStartsAt(), e.getDurationMinutes(), e.getRsvpCount(), e.getStatus());
        }
    }

    public record EventDetail(EventSummary event, String description, String location, boolean attending) {
    }
}
