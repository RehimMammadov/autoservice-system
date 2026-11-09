ALTER TABLE reservations DROP CONSTRAINT reservations_status_check;

ALTER TABLE reservations ADD CONSTRAINT reservations_status_check
    CHECK (status IN ('RESERVED', 'WAITING_PARTS', 'RELEASED', 'CONSUMED'));

CREATE TABLE processed_commands (
    command_id   UUID PRIMARY KEY,
    command_type VARCHAR(100) NOT NULL,
    visit_id     BIGINT       NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

UPDATE spare_parts sp
SET stock_quantity    = sp.stock_quantity - rl.quantity,
    reserved_quantity = sp.reserved_quantity - rl.quantity,
    updated_at        = now()
FROM reservation_lines rl
JOIN reservations r ON r.id = rl.reservation_id
WHERE r.visit_id = 11
  AND r.status = 'RESERVED'
  AND rl.status = 'RESERVED'
  AND rl.part_number = sp.part_number;

UPDATE reservations
SET status     = 'CONSUMED',
    updated_at = now()
WHERE visit_id = 11
  AND status = 'RESERVED';
