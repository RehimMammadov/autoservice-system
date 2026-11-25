ALTER TABLE visit_parts DROP CONSTRAINT visit_parts_status_check;

ALTER TABLE visit_parts ADD CONSTRAINT visit_parts_status_check
    CHECK (status IN ('RESERVED', 'MISSING', 'CONSUMED'));

UPDATE visit_parts vp
SET status     = 'CONSUMED',
    updated_at = now()
FROM inspections i
WHERE i.visit_id = vp.visit_id
  AND i.status IN ('REPAIRED', 'CLOSED')
  AND i.repair_completed_at IS NOT NULL
  AND vp.status = 'RESERVED';
