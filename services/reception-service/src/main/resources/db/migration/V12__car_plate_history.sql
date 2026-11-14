ALTER TABLE cars
    ALTER COLUMN plate_number DROP NOT NULL;

ALTER TABLE visits
    ADD COLUMN plate_number VARCHAR(12);

UPDATE visits v
SET plate_number = c.plate_number
FROM cars c
WHERE c.id = v.car_id;

ALTER TABLE visits
    ALTER COLUMN plate_number SET NOT NULL;

CREATE TABLE car_plates (
    id           BIGSERIAL   PRIMARY KEY,
    car_id       BIGINT      NOT NULL REFERENCES cars (id),
    plate_number VARCHAR(12) NOT NULL,
    assigned_at  TIMESTAMPTZ NOT NULL,
    removed_at   TIMESTAMPTZ
);

CREATE INDEX idx_car_plates_car ON car_plates (car_id);
CREATE INDEX idx_car_plates_plate ON car_plates (plate_number);

INSERT INTO car_plates (car_id, plate_number, assigned_at)
SELECT c.id,
       c.plate_number,
       LEAST(c.created_at, (SELECT min(v.arrived_at) FROM visits v WHERE v.car_id = c.id))
FROM cars c;
