package com.peersphere.contribution.ledger;

import java.util.function.Predicate;

/** Badges, earned automatically when a total reaches the threshold. */
public enum AchievementCode {
    FIRST_ACCEPTED_ANSWER("First accepted answer", s -> s.getAcceptedAnswers() >= 1),
    HELPFUL_10("10 accepted answers", s -> s.getAcceptedAnswers() >= 10),
    FIRST_CLASS("Taught a first class", s -> s.getClassesConducted() >= 1),
    TEACHER_5("Taught 5 classes", s -> s.getClassesConducted() >= 5),
    FIRST_MENTORSHIP("Completed a first mentorship", s -> s.getMentorshipsCompleted() >= 1),
    MENTOR_5("Completed 5 mentorships", s -> s.getMentorshipsCompleted() >= 5),
    EVENT_ORGANIZER("Organized a community event", s -> s.getEventsOrganized() >= 1),
    VOLUNTEER_10H("10 verified volunteering hours", s -> s.getVolunteeringMinutes() >= 600),
    POINTS_100("100 contribution points", s -> s.getTotalPoints() >= 100),
    POINTS_500("500 contribution points", s -> s.getTotalPoints() >= 500);

    private final String description;
    private final Predicate<ContributionSummary> earnedWhen;

    AchievementCode(String description, Predicate<ContributionSummary> earnedWhen) {
        this.description = description;
        this.earnedWhen = earnedWhen;
    }

    public String description() {
        return description;
    }

    boolean isEarnedBy(ContributionSummary summary) {
        return earnedWhen.test(summary);
    }
}
