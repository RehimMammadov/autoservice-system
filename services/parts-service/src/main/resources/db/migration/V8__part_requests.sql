CREATE TABLE part_requests (
    id                BIGSERIAL    PRIMARY KEY,
    visit_id          BIGINT       NOT NULL,
    plate_number      VARCHAR(12),
    part_id           BIGINT       REFERENCES spare_parts (id),
    part_number       VARCHAR(30),
    part_name         VARCHAR(100) NOT NULL,
    quantity          INTEGER      NOT NULL CHECK (quantity BETWEEN 1 AND 100),
    comment           VARCHAR(300),
    requested_by      VARCHAR(50)  NOT NULL,
    status            VARCHAR(20)  NOT NULL CHECK (status IN ('NEW', 'ORDERED', 'RECEIVED', 'ISSUED', 'REJECTED')),
    supplier_order_id BIGINT       REFERENCES supplier_orders (id),
    reject_reason     VARCHAR(300),
    handled_by        VARCHAR(50),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    ordered_at        TIMESTAMPTZ,
    received_at       TIMESTAMPTZ,
    closed_at         TIMESTAMPTZ,
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_part_requests_status ON part_requests (status);
CREATE INDEX idx_part_requests_visit ON part_requests (visit_id);
CREATE INDEX idx_part_requests_supplier_order ON part_requests (supplier_order_id);
