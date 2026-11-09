ALTER TABLE spare_parts
    ADD COLUMN min_stock_level  INTEGER NOT NULL DEFAULT 0 CHECK (min_stock_level >= 0),
    ADD COLUMN reorder_quantity INTEGER NOT NULL DEFAULT 10 CHECK (reorder_quantity > 0);

CREATE TABLE suppliers (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(100) NOT NULL UNIQUE,
    phone         VARCHAR(20),
    email         VARCHAR(100),
    delivery_days INTEGER      NOT NULL CHECK (delivery_days BETWEEN 0 AND 90),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE part_suppliers (
    id            BIGSERIAL PRIMARY KEY,
    part_id       BIGINT         NOT NULL REFERENCES spare_parts (id) ON DELETE CASCADE,
    supplier_id   BIGINT         NOT NULL REFERENCES suppliers (id) ON DELETE CASCADE,
    price         NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    delivery_days INTEGER        NOT NULL CHECK (delivery_days BETWEEN 0 AND 90),
    CONSTRAINT uk_part_suppliers UNIQUE (part_id, supplier_id)
);

CREATE TABLE part_analogs (
    part_id   BIGINT NOT NULL REFERENCES spare_parts (id) ON DELETE CASCADE,
    analog_id BIGINT NOT NULL REFERENCES spare_parts (id) ON DELETE CASCADE,
    PRIMARY KEY (part_id, analog_id),
    CONSTRAINT part_analogs_not_self CHECK (part_id <> analog_id)
);

CREATE TABLE supplier_orders (
    id           BIGSERIAL PRIMARY KEY,
    part_id      BIGINT         NOT NULL REFERENCES spare_parts (id),
    supplier_id  BIGINT         NOT NULL REFERENCES suppliers (id),
    quantity     INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price   NUMERIC(10, 2) NOT NULL CHECK (unit_price >= 0),
    reason       VARCHAR(20)    NOT NULL CHECK (reason IN ('LOW_STOCK', 'CUSTOMER_WAITING', 'MANUAL')),
    status       VARCHAR(20)    NOT NULL CHECK (status IN ('ORDERED', 'DELIVERED', 'CANCELLED')),
    expected_at  TIMESTAMPTZ    NOT NULL,
    delivered_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uk_supplier_orders_open_part ON supplier_orders (part_id) WHERE status = 'ORDERED';
CREATE INDEX idx_supplier_orders_status ON supplier_orders (status);

INSERT INTO suppliers (name, phone, email, delivery_days) VALUES
    ('AutoParts Baku',        '+994124410101', 'orders@autoparts.az',     1),
    ('Caspian Motors Supply', '+994124420202', 'sales@caspianmotors.az',  3),
    ('EuroParts Import',      '+994124430303', 'import@europarts.az',     7);

INSERT INTO spare_parts (part_number, name, price, stock_quantity, reserved_quantity) VALUES
    ('BRK-PAD-011', 'Brake pads, front set (Bosch)', 92.00, 5, 0),
    ('FLT-OIL-013', 'Oil filter (Mann)',             17.00, 6, 0);

UPDATE spare_parts sp
SET min_stock_level  = m.min_level,
    reorder_quantity = m.reorder_qty
FROM (VALUES
    ('ALT-HY-001',   1,  2),
    ('BAT-TRM-002',  5, 20),
    ('BRG-KS-010',   4,  8),
    ('PNT-VW-404',   1,  2),
    ('BRK-PAD-001',  4, 10),
    ('BRK-DSC-002',  2,  6),
    ('FLT-OIL-003',  5, 20),
    ('OIL-5W30-004', 6, 20),
    ('RAD-CLN-005',  1,  2),
    ('SHK-ABS-006',  2,  4),
    ('SPK-PLG-007', 10, 40),
    ('BRK-FLD-008',  4, 12),
    ('CLT-ANT-009',  4, 10),
    ('FLT-AIR-010',  3, 10),
    ('BRK-PAD-011',  2,  6),
    ('FLT-OIL-013',  3, 10)
) AS m (part_number, min_level, reorder_qty)
WHERE sp.part_number = m.part_number;

INSERT INTO part_suppliers (part_id, supplier_id, price, delivery_days)
SELECT sp.id, s.id, ROUND(sp.price * o.price_factor, 2), s.delivery_days
FROM spare_parts sp
CROSS JOIN suppliers s
JOIN (VALUES
    ('AutoParts Baku',        0.80),
    ('Caspian Motors Supply', 0.70),
    ('EuroParts Import',      0.60)
) AS o (supplier, price_factor) ON o.supplier = s.name
WHERE NOT (s.name = 'EuroParts Import' AND sp.part_number IN ('BAT-TRM-002', 'SPK-PLG-007'));

INSERT INTO part_analogs (part_id, analog_id)
SELECT a.id, b.id
FROM (VALUES
    ('BRK-PAD-001', 'BRK-PAD-011'),
    ('FLT-OIL-003', 'FLT-OIL-013')
) AS pairs (first, second)
JOIN spare_parts a ON a.part_number = pairs.first
JOIN spare_parts b ON b.part_number = pairs.second
UNION ALL
SELECT b.id, a.id
FROM (VALUES
    ('BRK-PAD-001', 'BRK-PAD-011'),
    ('FLT-OIL-003', 'FLT-OIL-013')
) AS pairs (first, second)
JOIN spare_parts a ON a.part_number = pairs.first
JOIN spare_parts b ON b.part_number = pairs.second;
