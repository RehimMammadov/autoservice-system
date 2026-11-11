ALTER TABLE visits
    ADD COLUMN payment_required BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN invoice_number   VARCHAR(30),
    ADD COLUMN invoice_status   VARCHAR(20),
    ADD COLUMN amount_due       NUMERIC(12, 2);
