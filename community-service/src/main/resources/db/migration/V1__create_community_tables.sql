CREATE TABLE communities (
    id           UUID PRIMARY KEY,
    name         VARCHAR(100)  NOT NULL UNIQUE,
    description  VARCHAR(2000) NOT NULL,
    category     VARCHAR(50),
    owner_id     UUID          NOT NULL,
    member_count INTEGER       NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE memberships (
    id           UUID PRIMARY KEY,
    community_id UUID        NOT NULL REFERENCES communities (id) ON DELETE CASCADE,
    user_id      UUID        NOT NULL,
    role         VARCHAR(20) NOT NULL,
    joined_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (community_id, user_id)
);

CREATE TABLE posts (
    id               UUID PRIMARY KEY,
    community_id     UUID           NOT NULL REFERENCES communities (id) ON DELETE CASCADE,
    author_id        UUID           NOT NULL,
    type             VARCHAR(20)    NOT NULL,
    title            VARCHAR(200)   NOT NULL,
    body             VARCHAR(10000) NOT NULL,
    comment_count    INTEGER        NOT NULL DEFAULT 0,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    last_activity_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE comments (
    id         UUID PRIMARY KEY,
    post_id    UUID          NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    author_id  UUID          NOT NULL,
    body       VARCHAR(5000) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE community_events (
    id               UUID PRIMARY KEY,
    community_id     UUID          NOT NULL REFERENCES communities (id) ON DELETE CASCADE,
    organizer_id     UUID          NOT NULL,
    title            VARCHAR(200)  NOT NULL,
    description      VARCHAR(5000) NOT NULL,
    location         VARCHAR(300),
    starts_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    duration_minutes INTEGER       NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    rsvp_count       INTEGER       NOT NULL DEFAULT 0,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE event_rsvps (
    id       UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES community_events (id) ON DELETE CASCADE,
    user_id  UUID NOT NULL,
    UNIQUE (event_id, user_id)
);

CREATE TABLE mentorship_requests (
    id         UUID PRIMARY KEY,
    mentee_id  UUID          NOT NULL,
    mentor_id  UUID          NOT NULL,
    message    VARCHAR(1000) NOT NULL,
    status     VARCHAR(20)   NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Events waiting to be sent to RabbitMQ (transactional outbox).
CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    event_type   VARCHAR(50)   NOT NULL,
    aggregate_id UUID          NOT NULL,
    payload      VARCHAR(2000) NOT NULL,
    occurred_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    UNIQUE (event_type, aggregate_id)
);

CREATE INDEX idx_memberships_user ON memberships (user_id);
CREATE INDEX idx_posts_community ON posts (community_id, last_activity_at);
CREATE INDEX idx_comments_post ON comments (post_id);
CREATE INDEX idx_events_community ON community_events (community_id, starts_at);
CREATE INDEX idx_mentorship_mentor ON mentorship_requests (mentor_id, status);
CREATE INDEX idx_mentorship_mentee ON mentorship_requests (mentee_id, status);
