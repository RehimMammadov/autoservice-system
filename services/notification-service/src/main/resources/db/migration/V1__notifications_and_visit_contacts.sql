CREATE TABLE visit_contacts (
    visit_id     BIGINT       PRIMARY KEY,
    client_id    BIGINT,
    client_name  VARCHAR(100),
    email        VARCHAR(100),
    phone        VARCHAR(20),
    plate_number VARCHAR(12)  NOT NULL,
    car          VARCHAR(110),
    bay_name     VARCHAR(50),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_visit_contacts_client ON visit_contacts (client_id);

CREATE TABLE notifications (
    id           BIGSERIAL     PRIMARY KEY,
    event_id     UUID          NOT NULL UNIQUE,
    event_type   VARCHAR(60)   NOT NULL,
    type         VARCHAR(30)   NOT NULL,
    visit_id     BIGINT        NOT NULL,
    client_id    BIGINT,
    plate_number VARCHAR(12),
    channel      VARCHAR(10)   NOT NULL CHECK (channel IN ('EMAIL', 'SMS', 'NONE')),
    recipient    VARCHAR(100),
    subject      VARCHAR(200)  NOT NULL,
    body         TEXT          NOT NULL,
    status       VARCHAR(10)   NOT NULL CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED')),
    attempts     INTEGER       NOT NULL DEFAULT 0,
    last_error   VARCHAR(500),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    sent_at      TIMESTAMPTZ
);

CREATE INDEX idx_notifications_visit ON notifications (visit_id);
CREATE INDEX idx_notifications_client ON notifications (client_id);
CREATE INDEX idx_notifications_status ON notifications (status, attempts);

CREATE TABLE processed_messages (
    event_id     UUID         PRIMARY KEY,
    event_type   VARCHAR(100) NOT NULL,
    topic        VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
