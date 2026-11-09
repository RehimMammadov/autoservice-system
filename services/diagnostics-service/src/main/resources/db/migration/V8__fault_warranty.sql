ALTER TABLE faults ADD COLUMN warranty_visit_id BIGINT;

CREATE INDEX idx_inspections_plate_repair_completed ON inspections (plate_number, repair_completed_at);
