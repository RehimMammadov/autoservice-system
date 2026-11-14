ALTER TABLE inspections
    ADD COLUMN client_complaint BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE inspections
SET client_complaint = FALSE
WHERE visit_type = 'SERVICE';
