ALTER TABLE inspections DROP CONSTRAINT inspections_status_check;

ALTER TABLE inspections ADD CONSTRAINT inspections_status_check
    CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'APPROVED', 'REJECTED', 'IN_REPAIR', 'REPAIRED', 'CLOSED', 'CANCELLED'));

ALTER TABLE inspections
    ADD COLUMN approved_at             TIMESTAMPTZ,
    ADD COLUMN repair_started_at       TIMESTAMPTZ,
    ADD COLUMN estimated_completion_at TIMESTAMPTZ,
    ADD COLUMN repair_completed_at     TIMESTAMPTZ;

ALTER TABLE faults
    ADD COLUMN approval_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD COLUMN decided_at TIMESTAMPTZ;

UPDATE faults f
SET approval_status = 'APPROVED',
    decided_at      = i.completed_at + INTERVAL '30 minutes'
FROM inspections i
WHERE f.inspection_id = i.id
  AND i.visit_id IN (8, 10, 11)
  AND i.status = 'COMPLETED';

UPDATE inspections i
SET status                  = 'IN_REPAIR',
    approved_at             = i.completed_at + INTERVAL '30 minutes',
    repair_started_at       = i.completed_at + INTERVAL '1 hour',
    estimated_completion_at = i.completed_at + INTERVAL '1 hour'
                              + make_interval(mins => (SELECT COALESCE(SUM(f.labor_hours), 0) * 60
                                                       FROM faults f WHERE f.inspection_id = i.id)::int)
WHERE i.visit_id IN (8, 10)
  AND i.status = 'COMPLETED';

UPDATE inspections i
SET status                  = 'REPAIRED',
    approved_at             = i.completed_at + INTERVAL '30 minutes',
    repair_started_at       = i.completed_at + INTERVAL '1 hour',
    estimated_completion_at = i.completed_at + INTERVAL '1 hour'
                              + make_interval(mins => (SELECT COALESCE(SUM(f.labor_hours), 0) * 60
                                                       FROM faults f WHERE f.inspection_id = i.id)::int),
    repair_completed_at     = i.completed_at + INTERVAL '1 hour'
                              + make_interval(mins => (SELECT COALESCE(SUM(f.labor_hours), 0) * 60
                                                       FROM faults f WHERE f.inspection_id = i.id)::int)
WHERE i.visit_id = 11
  AND i.status = 'COMPLETED';
