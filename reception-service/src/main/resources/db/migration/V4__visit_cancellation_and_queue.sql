ALTER TABLE visits DROP CONSTRAINT visits_status_check;

ALTER TABLE visits ADD CONSTRAINT visits_status_check CHECK (status IN (
    'WAITING_BAY', 'WAITING_INSPECTION', 'INSPECTED', 'WAITING_APPROVAL', 'WAITING_PARTS',
    'IN_REPAIR', 'READY', 'RELEASED', 'REJECTED_BY_CLIENT', 'CANCELLED'));

ALTER TABLE visits ADD COLUMN cancel_reason VARCHAR(300);

DROP INDEX ux_visits_one_active_per_car;

CREATE UNIQUE INDEX ux_visits_one_active_per_car ON visits (car_id) WHERE status NOT IN ('RELEASED', 'CANCELLED');

CREATE INDEX idx_visits_waiting_queue ON visits (arrived_at, id) WHERE status = 'WAITING_BAY';
