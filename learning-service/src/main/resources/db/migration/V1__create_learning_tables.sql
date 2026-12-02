CREATE TABLE subjects (
    id   UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE questions (
    id                 UUID PRIMARY KEY,
    author_id          UUID          NOT NULL,
    subject_id         UUID          NOT NULL REFERENCES subjects (id),
    topic              VARCHAR(100),
    title              VARCHAR(200)  NOT NULL,
    body               VARCHAR(10000) NOT NULL,
    accepted_answer_id UUID,
    answer_count       INTEGER       NOT NULL DEFAULT 0,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    last_activity_at   TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE question_links (
    question_id UUID         NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    url         VARCHAR(500) NOT NULL,
    PRIMARY KEY (question_id, url)
);

CREATE TABLE answers (
    id          UUID PRIMARY KEY,
    question_id UUID           NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    author_id   UUID           NOT NULL,
    body        VARCHAR(10000) NOT NULL,
    vote_count  INTEGER        NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE answer_votes (
    id        UUID PRIMARY KEY,
    answer_id UUID NOT NULL REFERENCES answers (id) ON DELETE CASCADE,
    user_id   UUID NOT NULL,
    UNIQUE (answer_id, user_id)
);

CREATE TABLE class_sessions (
    id               UUID PRIMARY KEY,
    instructor_id    UUID          NOT NULL,
    subject_id       UUID          NOT NULL REFERENCES subjects (id),
    topic            VARCHAR(100),
    title            VARCHAR(200)  NOT NULL,
    description      VARCHAR(5000) NOT NULL,
    prerequisites    VARCHAR(1000),
    capacity         INTEGER       NOT NULL,
    enrolled_count   INTEGER       NOT NULL DEFAULT 0,
    starts_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    duration_minutes INTEGER       NOT NULL,
    meeting_link     VARCHAR(500)  NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK (enrolled_count >= 0 AND enrolled_count <= capacity)
);

CREATE TABLE class_resources (
    class_id UUID         NOT NULL REFERENCES class_sessions (id) ON DELETE CASCADE,
    url      VARCHAR(500) NOT NULL,
    PRIMARY KEY (class_id, url)
);

CREATE TABLE enrollments (
    id          UUID PRIMARY KEY,
    class_id    UUID NOT NULL REFERENCES class_sessions (id) ON DELETE CASCADE,
    user_id     UUID NOT NULL,
    enrolled_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (class_id, user_id)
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

CREATE INDEX idx_questions_subject ON questions (subject_id);
CREATE INDEX idx_questions_activity ON questions (last_activity_at);
CREATE INDEX idx_answers_question ON answers (question_id);
CREATE INDEX idx_classes_starts ON class_sessions (starts_at);
CREATE INDEX idx_enrollments_user ON enrollments (user_id);
