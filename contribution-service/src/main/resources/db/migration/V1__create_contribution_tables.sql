-- Points per activity (per verified hour for volunteering) and how many awards a user can earn per UTC day.
CREATE TABLE point_rules (
    event_type  VARCHAR(50) PRIMARY KEY,
    points      INTEGER NOT NULL CHECK (points >= 0),
    max_per_day INTEGER CHECK (max_per_day IS NULL OR max_per_day > 0),
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

INSERT INTO point_rules (event_type, points, max_per_day, updated_at) VALUES
    ('AnswerAccepted', 10, 10, CURRENT_TIMESTAMP),
    ('ClassCompleted', 20, 3, CURRENT_TIMESTAMP),
    ('MentorshipCompleted', 15, 5, CURRENT_TIMESTAMP),
    ('CommunityEventCompleted', 25, 2, CURRENT_TIMESTAMP),
    ('VolunteeringApproved', 5, NULL, CURRENT_TIMESTAMP);

-- Every point transaction. The two unique keys stop one activity from being rewarded twice.
CREATE TABLE ledger_entries (
    id                UUID PRIMARY KEY,
    user_id           UUID        NOT NULL,
    event_type        VARCHAR(50) NOT NULL,
    source_id         UUID        NOT NULL,
    event_id          UUID        NOT NULL UNIQUE,
    points            INTEGER     NOT NULL,
    volunteer_minutes INTEGER,
    note              VARCHAR(200),
    occurred_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (event_type, source_id)
);

CREATE TABLE contribution_summaries (
    user_id               UUID PRIMARY KEY,
    total_points          INTEGER NOT NULL DEFAULT 0,
    accepted_answers      INTEGER NOT NULL DEFAULT 0,
    classes_conducted     INTEGER NOT NULL DEFAULT 0,
    mentorships_completed INTEGER NOT NULL DEFAULT 0,
    events_organized      INTEGER NOT NULL DEFAULT 0,
    volunteering_minutes  INTEGER NOT NULL DEFAULT 0,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE achievements (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL,
    code       VARCHAR(50) NOT NULL,
    awarded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (user_id, code)
);

CREATE TABLE volunteering_opportunities (
    id               UUID PRIMARY KEY,
    creator_id       UUID          NOT NULL,
    title            VARCHAR(200)  NOT NULL,
    description      VARCHAR(5000) NOT NULL,
    location         VARCHAR(300),
    starts_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    duration_minutes INTEGER       NOT NULL,
    capacity         INTEGER       NOT NULL,
    registered_count INTEGER       NOT NULL DEFAULT 0,
    status           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK (registered_count >= 0 AND registered_count <= capacity)
);

CREATE TABLE volunteering_registrations (
    id               UUID PRIMARY KEY,
    opportunity_id   UUID        NOT NULL REFERENCES volunteering_opportunities (id) ON DELETE CASCADE,
    user_id          UUID        NOT NULL,
    status           VARCHAR(20) NOT NULL,
    claimed_minutes  INTEGER,
    student_note     VARCHAR(1000),
    approved_minutes INTEGER,
    reviewer_id      UUID,
    review_comment   VARCHAR(1000),
    registered_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at     TIMESTAMP WITH TIME ZONE,
    reviewed_at      TIMESTAMP WITH TIME ZONE,
    UNIQUE (opportunity_id, user_id)
);

CREATE INDEX idx_ledger_user ON ledger_entries (user_id, occurred_at);
CREATE INDEX idx_summaries_points ON contribution_summaries (total_points);
CREATE INDEX idx_opportunities_starts ON volunteering_opportunities (starts_at);
CREATE INDEX idx_registrations_user ON volunteering_registrations (user_id);
