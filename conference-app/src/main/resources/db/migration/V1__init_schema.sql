CREATE TABLE talks
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(255) NOT NULL,
    speaker     VARCHAR(255) NOT NULL,
    time_slot   VARCHAR(255) NOT NULL,
    room        VARCHAR(255) NOT NULL,
    description VARCHAR(1000)
);

CREATE TABLE comments
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    talk_id    UUID          NOT NULL REFERENCES talks (id) ON DELETE CASCADE,
    author_id  VARCHAR(255)  NOT NULL,
    text       VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL
);

CREATE TABLE ratings
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    talk_id     UUID         NOT NULL REFERENCES talks (id) ON DELETE CASCADE,
    attendee_id VARCHAR(255) NOT NULL,
    score       INTEGER      NOT NULL CHECK (score BETWEEN 1 AND 5),
    CONSTRAINT uq_ratings_talk_attendee UNIQUE (talk_id, attendee_id)
);