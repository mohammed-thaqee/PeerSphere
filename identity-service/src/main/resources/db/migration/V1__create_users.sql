CREATE TABLE users (
    id                     UUID PRIMARY KEY,
    email                  VARCHAR(254) NOT NULL UNIQUE,
    password_hash          VARCHAR(100) NOT NULL,
    full_name              VARCHAR(100) NOT NULL,
    status                 VARCHAR(30)  NOT NULL,
    failed_login_attempts  INTEGER      NOT NULL DEFAULT 0,
    locked_until           TIMESTAMP WITH TIME ZONE,
    department             VARCHAR(100),
    academic_year          INTEGER,
    graduation_year        INTEGER,
    bio                    VARCHAR(1000),
    current_organization   VARCHAR(150),
    professional_domain    VARCHAR(150),
    experience             VARCHAR(2000),
    willing_to_mentor      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE user_roles (
    user_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role    VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE user_skills (
    user_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    skill   VARCHAR(50) NOT NULL,
    PRIMARY KEY (user_id, skill)
);

CREATE TABLE user_interests (
    user_id  UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    interest VARCHAR(50) NOT NULL,
    PRIMARY KEY (user_id, interest)
);

CREATE INDEX idx_users_status ON users (status);
