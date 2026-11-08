ALTER TABLE visits ADD COLUMN estimated_ready_at TIMESTAMPTZ;

UPDATE visits
SET estimated_ready_at = now() + INTERVAL '3 hours'
WHERE status = 'IN_REPAIR';
