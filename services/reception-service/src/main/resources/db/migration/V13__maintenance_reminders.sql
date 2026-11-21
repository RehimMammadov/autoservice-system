ALTER TABLE cars
    ADD COLUMN oil_interval_km INTEGER NOT NULL DEFAULT 10000 CHECK (oil_interval_km IN (5000, 7500, 10000));

CREATE TABLE car_maintenance_records (
    car_id      BIGINT      NOT NULL REFERENCES cars (id) ON DELETE CASCADE,
    item        VARCHAR(20) NOT NULL CHECK (item IN ('ENGINE_OIL', 'AIR_FILTER', 'CABIN_FILTER', 'FUEL_FILTER',
                                                     'ANTIFREEZE', 'BRAKE_FLUID', 'GEARBOX_OIL')),
    mileage     INTEGER     NOT NULL CHECK (mileage >= 0),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (car_id, item)
);

CREATE TABLE maintenance_reminders (
    id            BIGSERIAL   PRIMARY KEY,
    car_id        BIGINT      NOT NULL REFERENCES cars (id) ON DELETE CASCADE,
    visit_id      BIGINT      NOT NULL,
    item          VARCHAR(20) NOT NULL,
    status        VARCHAR(10) NOT NULL CHECK (status IN ('DUE', 'DUE_SOON')),
    basis_mileage INTEGER     NOT NULL,
    car_mileage   INTEGER     NOT NULL,
    sent_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (car_id, item, status, basis_mileage)
);

CREATE INDEX idx_maintenance_reminders_car ON maintenance_reminders (car_id, sent_at DESC);
