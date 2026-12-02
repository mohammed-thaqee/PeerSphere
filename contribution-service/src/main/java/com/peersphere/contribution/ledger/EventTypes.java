package com.peersphere.contribution.ledger;

/** Names of the events other services publish, plus the one raised here by volunteering approval. */
public final class EventTypes {

    public static final String ANSWER_ACCEPTED = "AnswerAccepted";
    public static final String CLASS_COMPLETED = "ClassCompleted";
    public static final String MENTORSHIP_COMPLETED = "MentorshipCompleted";
    public static final String COMMUNITY_EVENT_COMPLETED = "CommunityEventCompleted";
    public static final String VOLUNTEERING_APPROVED = "VolunteeringApproved";

    private EventTypes() {
    }
}
