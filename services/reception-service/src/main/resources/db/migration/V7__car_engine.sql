ALTER TABLE cars
    ADD COLUMN fuel_type     VARCHAR(20) CHECK (fuel_type IN ('PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC')),
    ADD COLUMN engine_volume NUMERIC(3, 1) CHECK (engine_volume BETWEEN 0.6 AND 8.0),
    ADD COLUMN engine_power  INTEGER CHECK (engine_power BETWEEN 40 AND 1500);

UPDATE cars c
SET fuel_type     = e.fuel_type,
    engine_volume = e.engine_volume,
    engine_power  = e.engine_power
FROM (VALUES
    ('10-TY-777', 'HYBRID', 2.5, 218),
    ('90-BM-505', 'DIESEL', 3.0, 286),
    ('77-MB-212', 'PETROL', 2.0, 197),
    ('10-HY-321', 'PETROL', 1.6, 128),
    ('99-KS-808', 'DIESEL', 2.0, 185),
    ('90-VW-404', 'PETROL', 1.8, 180),
    ('10-LD-111', 'PETROL', 1.6, 106)
) AS e (plate, fuel_type, engine_volume, engine_power)
WHERE c.plate_number = e.plate;
