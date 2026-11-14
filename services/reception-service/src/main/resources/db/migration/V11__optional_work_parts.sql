ALTER TABLE service_work_parts
    ADD COLUMN optional BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE service_work_parts
SET optional = TRUE
WHERE work_code = 'OIL_CHANGE'
  AND part_category = 'OIL_FILTER';
