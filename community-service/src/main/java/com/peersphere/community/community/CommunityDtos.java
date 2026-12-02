package com.peersphere.community.community;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class CommunityDtos {

    private CommunityDtos() {
    }

    public record CreateCommunityRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 2000) String description,
            @Size(max = 50) String category) {
    }

    public record RoleRequest(@NotNull MemberRole role) {
    }

    public record CommunitySummary(UUID id, String name, String category, int memberCount, UUID ownerId) {
        static CommunitySummary from(Community c) {
            return new CommunitySummary(c.getId(), c.getName(), c.getCategory(), c.getMemberCount(), c.getOwnerId());
        }
    }

    /** myRole is null if the caller has not joined. */
    public record CommunityDetail(CommunitySummary community, String description, Instant createdAt,
                                  MemberRole myRole) {
    }

    public record MemberResponse(UUID userId, MemberRole role, Instant joinedAt) {
        static MemberResponse from(Membership m) {
            return new MemberResponse(m.getUserId(), m.getRole(), m.getJoinedAt());
        }
    }
}
