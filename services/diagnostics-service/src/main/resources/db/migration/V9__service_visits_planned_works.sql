ALTER TABLE reception_visits
    ALTER COLUMN complaint DROP NOT NULL,
    ADD COLUMN visit_type VARCHAR(10) NOT NULL DEFAULT 'REPAIR' CHECK (visit_type IN ('REPAIR', 'SERVICE'));

CREATE TABLE planned_works (
    id          BIGSERIAL     PRIMARY KEY,
    visit_id    BIGINT        NOT NULL REFERENCES reception_visits (visit_id) ON DELETE CASCADE,
    code        VARCHAR(30)   NOT NULL,
    title       VARCHAR(150)  NOT NULL,
    category    VARCHAR(20)   NOT NULL,
    labor_hours NUMERIC(5, 2) NOT NULL
);

CREATE INDEX idx_planned_works_visit ON planned_works (visit_id);

CREATE TABLE planned_work_parts (
    planned_work_id BIGINT       NOT NULL REFERENCES planned_works (id) ON DELETE CASCADE,
    part_number     VARCHAR(30)  NOT NULL,
    part_name       VARCHAR(100) NOT NULL,
    quantity        INTEGER      NOT NULL CHECK (quantity > 0)
);

ALTER TABLE inspections
    ADD COLUMN visit_type VARCHAR(10) NOT NULL DEFAULT 'REPAIR' CHECK (visit_type IN ('REPAIR', 'SERVICE'));

ALTER TABLE faults
    ADD COLUMN ordered   BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN work_code VARCHAR(30);
