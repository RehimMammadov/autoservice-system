ALTER TABLE billing_documents DROP CONSTRAINT billing_documents_status_check;

ALTER TABLE billing_documents ADD CONSTRAINT billing_documents_status_check
    CHECK (status IN ('ISSUED', 'PREPAID', 'UNPAID', 'PARTIALLY_PAID', 'PAID'));

ALTER TABLE billing_documents
    ADD COLUMN bay_name            VARCHAR(50),
    ADD COLUMN arrived_at          TIMESTAMPTZ,
    ADD COLUMN inspector           VARCHAR(100),
    ADD COLUMN ready_by            TIMESTAMPTZ,
    ADD COLUMN subtotal            NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN discount_percent    NUMERIC(5, 2)  NOT NULL DEFAULT 0,
    ADD COLUMN discount_amount     NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN warranty_amount     NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN prepayment_required NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN prepaid_amount      NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN refund_due          NUMERIC(12, 2) NOT NULL DEFAULT 0;

ALTER TABLE billing_lines ADD COLUMN warranty BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE billing_documents
SET subtotal = total;

UPDATE billing_documents
SET prepayment_required = ROUND(parts_total * 0.5, 2)
WHERE kind = 'ESTIMATE'
  AND parts_total >= 300;

UPDATE billing_documents d
SET bay_name   = v.bay_name,
    arrived_at = d.issued_at - INTERVAL '2 hours',
    inspector  = v.inspector
FROM (VALUES
    (8,  'Bay 3', 'Farid Huseynov'),
    (10, 'Bay 4', 'Vugar Babayev'),
    (11, 'Bay 5', 'Elchin Rzayev')
) AS v (visit_id, bay_name, inspector)
WHERE d.visit_id = v.visit_id;
