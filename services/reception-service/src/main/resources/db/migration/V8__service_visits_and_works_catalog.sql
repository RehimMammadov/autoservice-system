ALTER TABLE visits
    ADD COLUMN visit_type VARCHAR(10) NOT NULL DEFAULT 'REPAIR' CHECK (visit_type IN ('REPAIR', 'SERVICE'));

ALTER TABLE visits ALTER COLUMN complaint DROP NOT NULL;

CREATE TABLE service_works (
    code        VARCHAR(30)   PRIMARY KEY,
    title       VARCHAR(150)  NOT NULL,
    description VARCHAR(300),
    category    VARCHAR(20)   NOT NULL CHECK (category IN ('ENGINE', 'ELECTRICAL', 'SUSPENSION', 'BODY')),
    labor_hours NUMERIC(5, 2) NOT NULL CHECK (labor_hours > 0),
    sort_order  INTEGER       NOT NULL,
    active      BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE service_work_parts (
    work_code     VARCHAR(30) NOT NULL REFERENCES service_works (code) ON DELETE CASCADE,
    part_category VARCHAR(30) NOT NULL,
    label         VARCHAR(60) NOT NULL,
    quantity      INTEGER     NOT NULL CHECK (quantity BETWEEN 1 AND 20),
    sort_order    INTEGER     NOT NULL,
    PRIMARY KEY (work_code, part_category)
);

CREATE TABLE visit_works (
    id          BIGSERIAL     PRIMARY KEY,
    visit_id    BIGINT        NOT NULL REFERENCES visits (id) ON DELETE CASCADE,
    code        VARCHAR(30)   NOT NULL,
    title       VARCHAR(150)  NOT NULL,
    category    VARCHAR(20)   NOT NULL,
    labor_hours NUMERIC(5, 2) NOT NULL
);

CREATE INDEX idx_visit_works_visit ON visit_works (visit_id);

CREATE TABLE visit_work_parts (
    visit_work_id BIGINT       NOT NULL REFERENCES visit_works (id) ON DELETE CASCADE,
    part_category VARCHAR(30)  NOT NULL,
    part_number   VARCHAR(30)  NOT NULL,
    part_name     VARCHAR(100) NOT NULL,
    quantity      INTEGER      NOT NULL CHECK (quantity BETWEEN 1 AND 20)
);

CREATE INDEX idx_visit_work_parts_work ON visit_work_parts (visit_work_id);

INSERT INTO service_works (code, title, description, category, labor_hours, sort_order) VALUES
    ('OIL_CHANGE',           'Engine oil and filter change', 'Drain old oil, replace the oil filter, fill new oil', 'ENGINE',     0.50,  10),
    ('TRANSMISSION_FLUID',   'Transmission fluid change',    'Automatic or manual gearbox fluid replacement',      'ENGINE',     1.00,  20),
    ('COOLANT_CHANGE',       'Coolant change',               'Flush the cooling system and fill new antifreeze',   'ENGINE',     0.80,  30),
    ('BRAKE_FLUID_CHANGE',   'Brake fluid change',           'Bleed the brake system with new fluid',              'SUSPENSION', 0.60,  40),
    ('TIMING_BELT',          'Timing belt replacement',      'Belt, tensioner and idler pulleys as a kit',         'ENGINE',     3.00,  50),
    ('TIMING_CHAIN',         'Timing chain replacement',     'Chain, guides and tensioner as a kit',               'ENGINE',     5.00,  60),
    ('SPARK_PLUGS',          'Spark plugs replacement',      'Set of four spark plugs',                            'ELECTRICAL', 0.80,  70),
    ('AIR_FILTER',           'Air filter replacement',       NULL,                                                 'ENGINE',     0.30,  80),
    ('CABIN_FILTER',         'Cabin filter replacement',     NULL,                                                 'BODY',       0.30,  90),
    ('FUEL_FILTER',          'Fuel filter replacement',      NULL,                                                 'ENGINE',     0.70, 100),
    ('BRAKE_PADS_FRONT',     'Front brake pads replacement', 'Front axle pad set',                                 'SUSPENSION', 1.00, 110),
    ('WHEEL_ALIGNMENT',      'Wheel alignment',              'Camber and toe adjustment on the stand',             'SUSPENSION', 1.00, 120),
    ('TIRE_CHANGE',          'Seasonal tire change',         'Swap and balance four wheels',                       'SUSPENSION', 1.00, 130),
    ('COMPUTER_DIAGNOSTICS', 'Computer diagnostics',         'Read error codes from all control units',            'ELECTRICAL', 0.50, 140);

INSERT INTO service_work_parts (work_code, part_category, label, quantity, sort_order) VALUES
    ('OIL_CHANGE',         'ENGINE_OIL',         'Engine oil',         1, 0),
    ('OIL_CHANGE',         'OIL_FILTER',         'Oil filter',         1, 1),
    ('TRANSMISSION_FLUID', 'TRANSMISSION_FLUID', 'Transmission fluid', 1, 0),
    ('COOLANT_CHANGE',     'COOLANT',            'Antifreeze',         1, 0),
    ('BRAKE_FLUID_CHANGE', 'BRAKE_FLUID',        'Brake fluid',        1, 0),
    ('TIMING_BELT',        'TIMING_BELT_KIT',    'Timing belt kit',    1, 0),
    ('TIMING_CHAIN',       'TIMING_CHAIN_KIT',   'Timing chain kit',   1, 0),
    ('SPARK_PLUGS',        'SPARK_PLUG',         'Spark plugs',        4, 0),
    ('AIR_FILTER',         'AIR_FILTER',         'Air filter',         1, 0),
    ('CABIN_FILTER',       'CABIN_FILTER',       'Cabin filter',       1, 0),
    ('FUEL_FILTER',        'FUEL_FILTER',        'Fuel filter',        1, 0),
    ('BRAKE_PADS_FRONT',   'BRAKE_PADS',         'Brake pads',         1, 0);
