ALTER TABLE inspections DROP CONSTRAINT inspections_status_check;

ALTER TABLE inspections ADD CONSTRAINT inspections_status_check
    CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'CLOSED', 'CANCELLED'));

CREATE TABLE reception_visits (
    visit_id     BIGINT PRIMARY KEY,
    plate_number VARCHAR(12)  NOT NULL,
    complaint    VARCHAR(500) NOT NULL,
    arrived_at   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE processed_messages (
    event_id     UUID PRIMARY KEY,
    event_type   VARCHAR(100) NOT NULL,
    topic        VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
