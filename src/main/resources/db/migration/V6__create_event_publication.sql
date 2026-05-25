CREATE TABLE IF NOT EXISTS event_publication (
    id                     UUID                         NOT NULL,
    completion_date        TIMESTAMP(9) WITH TIME ZONE,
    event_type             VARCHAR(512)                 NOT NULL,
    listener_id            VARCHAR(512)                 NOT NULL,
    publication_date       TIMESTAMP(9) WITH TIME ZONE  NOT NULL,
    serialized_event       VARCHAR(4000)                NOT NULL,
    status                 VARCHAR(20),
    completion_attempts    INT,
    last_resubmission_date TIMESTAMP(9) WITH TIME ZONE,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS ix_event_publication_listener_id_serialized_event
    ON event_publication (listener_id, serialized_event);

CREATE INDEX IF NOT EXISTS ix_event_publication_completion_date
    ON event_publication (completion_date);
