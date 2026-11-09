ALTER TABLE inspections ADD COLUMN estimate_sent_at TIMESTAMPTZ;

UPDATE inspections
SET estimate_sent_at = completed_at
WHERE status IN ('APPROVED', 'REJECTED', 'IN_REPAIR', 'REPAIRED', 'CLOSED')
  AND completed_at IS NOT NULL;
