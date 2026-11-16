CREATE TABLE staff_notifications (
    id         BIGSERIAL    PRIMARY KEY,
    event_id   UUID         NOT NULL UNIQUE,
    type       VARCHAR(30)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    message    VARCHAR(500),
    link       VARCHAR(200),
    visit_id   BIGINT,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_staff_notifications_created ON staff_notifications (created_at DESC);

CREATE TABLE staff_notification_roles (
    notification_id BIGINT      NOT NULL REFERENCES staff_notifications (id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL,
    PRIMARY KEY (notification_id, role)
);

CREATE INDEX idx_staff_notification_roles_role ON staff_notification_roles (role);

CREATE TABLE staff_inboxes (
    username     VARCHAR(50) PRIMARY KEY,
    last_read_at TIMESTAMPTZ NOT NULL
);
