package com.peersphere.contribution.ledger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** The only place where points are calculated and recorded. */
@Service
public class ContributionService {

    public enum Outcome { AWARDED, CAPPED, DUPLICATE, NO_RULE }

    private static final Logger log = LoggerFactory.getLogger(ContributionService.class);

    private final PointRuleRepository rules;
    private final LedgerRepository ledger;
    private final SummaryRepository summaries;
    private final AchievementRepository achievements;
    private final Clock clock;

    public ContributionService(PointRuleRepository rules, LedgerRepository ledger, SummaryRepository summaries,
                               AchievementRepository achievements, Clock clock) {
        this.rules = rules;
        this.ledger = ledger;
        this.summaries = summaries;
        this.achievements = achievements;
        this.clock = clock;
    }

    /**
     * Safe to call again with the same event: a repeat changes nothing. Activity beyond the rule's
     * daily limit is recorded with zero points, so a flood of events cannot inflate the total.
     */
    @Transactional
    public Outcome award(Award award) {
        if (ledger.existsByEventId(award.eventId())
                || ledger.existsByEventTypeAndSourceId(award.eventType(), award.sourceId())) {
            return Outcome.DUPLICATE;
        }
        PointRule rule = rules.findById(award.eventType()).orElse(null);
        if (rule == null) {
            log.warn("No point rule for event type {}; ignoring", award.eventType());
            return Outcome.NO_RULE;
        }

        boolean volunteering = EventTypes.VOLUNTEERING_APPROVED.equals(award.eventType());
        int minutes = volunteering && award.minutes() != null ? award.minutes() : 0;
        int points = volunteering ? minutes * rule.getPoints() / 60 : rule.getPoints();
        String note = null;

        if (rule.getMaxPerDay() != null) {
            Instant dayStart = award.occurredAt().atZone(ZoneOffset.UTC).toLocalDate()
                    .atStartOfDay(ZoneOffset.UTC).toInstant();
            long today = ledger.countRewarded(award.userId(), award.eventType(), dayStart,
                    dayStart.plusSeconds(24 * 3600L));
            if (today >= rule.getMaxPerDay()) {
                points = 0;
                note = "Daily limit reached";
            }
        }

        Instant now = clock.instant();
        ledger.save(new LedgerEntry(award.userId(), award.eventType(), award.sourceId(), award.eventId(), points,
                volunteering ? minutes : null, note, award.occurredAt(), now));
        if (points == 0) {
            return Outcome.CAPPED;
        }

        ContributionSummary summary = summaries.findByIdForUpdate(award.userId())
                .orElseGet(() -> summaries.save(new ContributionSummary(award.userId(), now)));
        summary.apply(award.eventType(), points, minutes, now);
        grantAchievements(summary, now);
        return Outcome.AWARDED;
    }

    private void grantAchievements(ContributionSummary summary, Instant now) {
        UUID userId = summary.getUserId();
        Set<String> have = achievements.findByUserIdOrderByAwardedAtAsc(userId).stream()
                .map(Achievement::getCode).collect(Collectors.toSet());
        for (AchievementCode code : AchievementCode.values()) {
            if (!have.contains(code.name()) && code.isEarnedBy(summary)) {
                achievements.save(new Achievement(userId, code.name(), now));
            }
        }
    }
}
