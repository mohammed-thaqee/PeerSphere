package com.peersphere.contribution.ledger;

import com.peersphere.contribution.common.ApiException;
import com.peersphere.contribution.common.PageResponse;
import com.peersphere.contribution.ledger.ContributionDtos.AchievementResponse;
import com.peersphere.contribution.ledger.ContributionDtos.HistoryEntry;
import com.peersphere.contribution.ledger.ContributionDtos.LeaderboardEntry;
import com.peersphere.contribution.ledger.ContributionDtos.ProfileResponse;
import com.peersphere.contribution.ledger.ContributionDtos.RuleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProfileService {

    private final SummaryRepository summaries;
    private final AchievementRepository achievements;
    private final LedgerRepository ledger;
    private final PointRuleRepository rules;
    private final Clock clock;

    public ProfileService(SummaryRepository summaries, AchievementRepository achievements, LedgerRepository ledger,
                          PointRuleRepository rules, Clock clock) {
        this.summaries = summaries;
        this.achievements = achievements;
        this.ledger = ledger;
        this.rules = rules;
        this.clock = clock;
    }

    /** A user with no contributions yet gets an empty profile. */
    public ProfileResponse profile(UUID userId) {
        ContributionSummary s = summaries.findById(userId).orElse(null);
        if (s == null) {
            return new ProfileResponse(userId, 0, null, 0, 0, 0, 0, 0, List.of());
        }
        List<AchievementResponse> badges = achievements.findByUserIdOrderByAwardedAtAsc(userId).stream()
                .map(a -> new AchievementResponse(a.getCode(), describe(a.getCode()), a.getAwardedAt()))
                .toList();
        Long rank = s.getTotalPoints() > 0 ? summaries.countByTotalPointsGreaterThan(s.getTotalPoints()) + 1 : null;
        return new ProfileResponse(userId, s.getTotalPoints(), rank, s.getAcceptedAnswers(), s.getClassesConducted(),
                s.getMentorshipsCompleted(), s.getEventsOrganized(), s.getVolunteeringMinutes(), badges);
    }

    public PageResponse<LeaderboardEntry> leaderboard(int page) {
        PageRequest request = PageRequest.of(page, PageResponse.SIZE,
                Sort.by(Sort.Order.desc("totalPoints"), Sort.Order.asc("userId")));
        Page<ContributionSummary> result = summaries.findByTotalPointsGreaterThan(0, request);

        List<LeaderboardEntry> entries = new ArrayList<>();
        long previousRank = 0;
        int previousPoints = -1;
        int index = 0;
        for (ContributionSummary s : result.getContent()) {
            long rank;
            if (index == 0) {
                // Counting the better scores keeps a tie that spans two pages at one rank.
                rank = summaries.countByTotalPointsGreaterThan(s.getTotalPoints()) + 1;
            } else if (s.getTotalPoints() == previousPoints) {
                rank = previousRank;
            } else {
                rank = (long) page * PageResponse.SIZE + index + 1;
            }
            entries.add(new LeaderboardEntry(rank, s.getUserId(), s.getTotalPoints()));
            previousRank = rank;
            previousPoints = s.getTotalPoints();
            index++;
        }
        return new PageResponse<>(entries, result.getNumber(), result.getTotalPages(), result.getTotalElements());
    }

    public PageResponse<HistoryEntry> history(UUID userId, int page) {
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("occurredAt")));
        return PageResponse.of(ledger.findByUserId(userId, request), HistoryEntry::from);
    }

    public List<RuleResponse> rules() {
        return rules.findAll(Sort.by("eventType")).stream().map(RuleResponse::from).toList();
    }

    @Transactional
    public RuleResponse updateRule(String eventType, int points, Integer maxPerDay) {
        PointRule rule = rules.findById(eventType)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Unknown event type"));
        rule.update(points, maxPerDay, clock.instant());
        return RuleResponse.from(rule);
    }

    private static String describe(String code) {
        try {
            return AchievementCode.valueOf(code).description();
        } catch (IllegalArgumentException e) {
            return code;
        }
    }
}
