ALTER TABLE inspections
    ADD COLUMN parts_status VARCHAR(20)
        CHECK (parts_status IN ('NOT_REQUIRED', 'PENDING', 'RESERVED', 'MISSING'));

UPDATE inspections
SET parts_status = 'RESERVED'
WHERE visit_id IN (8, 10, 11)
  AND status IN ('IN_REPAIR', 'REPAIRED');

CREATE TABLE visit_parts (
    id          BIGSERIAL PRIMARY KEY,
    visit_id    BIGINT         NOT NULL,
    part_number VARCHAR(30)    NOT NULL,
    part_name   VARCHAR(100)   NOT NULL,
    quantity    INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price  NUMERIC(10, 2),
    status      VARCHAR(20)    NOT NULL CHECK (status IN ('RESERVED', 'MISSING')),
    updated_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_visit_parts_visit_part UNIQUE (visit_id, part_number)
);

INSERT INTO visit_parts (visit_id, part_number, part_name, quantity, unit_price, status) VALUES
    (8,  'ALT-HY-001',  'Alternator assembly',      1, 420.00, 'RESERVED'),
    (8,  'BAT-TRM-002', 'Battery terminal set',     1,  18.50, 'RESERVED'),
    (10, 'BRG-KS-010',  'Front wheel bearing',      2,  95.00, 'RESERVED'),
    (11, 'PNT-VW-404',  'Paint kit, Reflex Silver', 1, 150.00, 'RESERVED');

ALTER TABLE reception_visits
    ADD COLUMN client_id          BIGINT,
    ADD COLUMN client_name        VARCHAR(100),
    ADD COLUMN client_phone       VARCHAR(20),
    ADD COLUMN client_email       VARCHAR(100),
    ADD COLUMN client_visit_count BIGINT,
    ADD COLUMN vin                VARCHAR(17),
    ADD COLUMN brand              VARCHAR(50),
    ADD COLUMN model              VARCHAR(50),
    ADD COLUMN manufacture_year   INTEGER,
    ADD COLUMN mileage            INTEGER,
    ADD COLUMN fuel_type          VARCHAR(20),
    ADD COLUMN engine_volume      NUMERIC(3, 1),
    ADD COLUMN engine_power       INTEGER,
    ADD COLUMN bay_name           VARCHAR(50),
    ADD COLUMN released_at        TIMESTAMPTZ;

INSERT INTO reception_visits (visit_id, plate_number, complaint, arrived_at, client_name, client_phone, client_email,
                              client_visit_count, vin, brand, model, manufacture_year, mileage, fuel_type,
                              engine_volume, engine_power, bay_name)
SELECT i.visit_id, i.plate_number, i.complaint, i.started_at, v.client_name, v.client_phone, v.client_email,
       v.visit_count, v.vin, v.brand, v.model, v.year, v.mileage, v.fuel_type, v.engine_volume, v.engine_power,
       v.bay_name
FROM (VALUES
    (8,  'Murad Guliyev',  '+994703334455', 'murad.guliyev@example.com',  2, 'KMHD841CBMU123456', 'Hyundai',    'Elantra',  2021, 45200,  'PETROL', 1.6, 128, 'Bay 3'),
    (10, 'Nigar Mammadli', '+994514445566', 'nigar.mammadli@example.com', 1, 'U5YPG81ABML123456', 'Kia',        'Sportage', 2022, 28700,  'DIESEL', 2.0, 185, 'Bay 4'),
    (11, 'Tural Huseynov', '+994775556677', 'tural.huseynov@example.com', 1, 'WVWZZZ3CZWE123456', 'Volkswagen', 'Passat',   2017, 154000, 'PETROL', 1.8, 180, 'Bay 5')
) AS v (visit_id, client_name, client_phone, client_email, visit_count, vin, brand, model, year, mileage, fuel_type,
        engine_volume, engine_power, bay_name)
JOIN inspections i ON i.visit_id = v.visit_id
ON CONFLICT (visit_id) DO NOTHING;
