ALTER TABLE part_requests
    DROP CONSTRAINT part_requests_status_check;

ALTER TABLE part_requests
    ADD CONSTRAINT part_requests_status_check
        CHECK (status IN ('NEW', 'ORDERED', 'RECEIVED', 'ISSUED', 'USED', 'REJECTED'));
