package com.peersphere.contribution.ledger;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ContributionDtos {

    private ContributionDtos() {
    }

    public record AchievementResponse(String code, String description, Instant awardedAt) {
    }

    /** rank is null until the user has earned at least one point. Users with equal points share a rank. */
    public record ProfileResponse(UUID userId, int totalPoints, Long rank, int acceptedAnswers, int classesConducted,
                                  int mentorshipsCompleted, int eventsOrganized, int verifiedVolunteeringMinutes,
                                  List<AchievementResponse> achievements) {
    }

    public record LeaderboardEntry(long rank, UUID userId, int totalPoints) {
    }

    public record HistoryEntry(String eventType, int points, Integer volunteerMinutes, String note,
                               Instant occurredAt) {
        static HistoryEntry from(LedgerEntry e) {
            return new HistoryEntry(e.getEventType(), e.getPoints(), e.getVolunteerMinutes(), e.getNote(),
                    e.getOccurredAt());
        }
    }

    public record RuleResponse(String eventType, int points, Integer maxPerDay, Instant updatedAt) {
        static RuleResponse from(PointRule r) {
            return new RuleResponse(r.getEventType(), r.getPoints(), r.getMaxPerDay(), r.getUpdatedAt());
        }
    }
}
