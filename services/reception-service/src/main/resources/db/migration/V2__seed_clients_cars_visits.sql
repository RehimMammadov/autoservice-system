INSERT INTO clients (full_name, phone, email) VALUES
    ('Elvin Aliyev',   '+994501112233', 'elvin.aliyev@example.com'),
    ('Leyla Hasanova', '+994552223344', 'leyla.hasanova@example.com'),
    ('Murad Guliyev',  '+994703334455', 'murad.guliyev@example.com'),
    ('Nigar Mammadli', '+994514445566', 'nigar.mammadli@example.com'),
    ('Tural Huseynov', '+994775556677', 'tural.huseynov@example.com');

INSERT INTO cars (plate_number, vin, brand, model, manufacture_year, mileage, owner_id)
SELECT v.plate, v.vin, v.brand, v.model, v.manufacture_year, v.mileage, c.id
FROM (VALUES
    ('10-TY-777', 'JTNB11HK103456789', 'Toyota',     'Camry',    2019, 78000,  '+994501112233'),
    ('90-BM-505', 'WBAKS410X00C12345', 'BMW',        'X5',       2020, 96500,  '+994552223344'),
    ('77-MB-212', 'WDD2130421A123456', 'Mercedes',   'E200',     2018, 132000, '+994703334455'),
    ('10-HY-321', 'KMHD841CBMU123456', 'Hyundai',    'Elantra',  2021, 45200,  '+994703334455'),
    ('99-KS-808', 'U5YPG81ABML123456', 'Kia',        'Sportage', 2022, 28700,  '+994514445566'),
    ('90-VW-404', 'WVWZZZ3CZWE123456', 'Volkswagen', 'Passat',   2017, 154000, '+994775556677'),
    ('10-LD-111', 'XTAGFL110KY123456', 'Lada',       'Vesta',    2020, 61000,  '+994775556677')
) AS v (plate, vin, brand, model, manufacture_year, mileage, phone)
JOIN clients c ON c.phone = v.phone;

INSERT INTO visits (car_id, client_id, complaint, mileage, status, arrived_at, released_at, updated_at)
SELECT car.id, car.owner_id, v.complaint, v.mileage, 'RELEASED', v.arrived_at, v.released_at, v.released_at
FROM (VALUES
    ('10-TY-777', 'Scheduled maintenance, oil change', 30000, TIMESTAMPTZ '2024-03-12 09:30:00+04', TIMESTAMPTZ '2024-03-12 15:00:00+04'),
    ('10-TY-777', 'Air conditioner not cooling',       41000, TIMESTAMPTZ '2024-09-20 10:00:00+04', TIMESTAMPTZ '2024-09-21 13:00:00+04'),
    ('10-TY-777', 'Scheduled maintenance, oil change', 52000, TIMESTAMPTZ '2025-02-15 09:00:00+04', TIMESTAMPTZ '2025-02-15 14:30:00+04'),
    ('10-TY-777', 'Check engine light on',             63000, TIMESTAMPTZ '2025-08-03 11:15:00+04', TIMESTAMPTZ '2025-08-04 17:00:00+04'),
    ('10-TY-777', 'Front suspension knocking',         72000, TIMESTAMPTZ '2026-04-18 09:45:00+04', TIMESTAMPTZ '2026-04-19 16:20:00+04'),
    ('90-BM-505', 'Scheduled maintenance',             85000, TIMESTAMPTZ '2025-11-10 10:30:00+04', TIMESTAMPTZ '2025-11-10 16:00:00+04')
) AS v (plate, complaint, mileage, arrived_at, released_at)
JOIN cars car ON car.plate_number = v.plate;

INSERT INTO visits (car_id, client_id, complaint, mileage, status, arrived_at, updated_at)
SELECT car.id, car.owner_id, v.complaint, car.mileage, v.status, v.arrived_at, v.arrived_at
FROM (VALUES
    ('90-BM-505', 'Engine overheating',          'WAITING_INSPECTION', now() - INTERVAL '2 hours'),
    ('77-MB-212', 'Strange noise from gearbox',  'WAITING_INSPECTION', now() - INTERVAL '90 minutes'),
    ('10-HY-321', 'Battery drains overnight',    'IN_REPAIR',          now() - INTERVAL '1 day'),
    ('99-KS-808', 'Steering wheel vibration',    'IN_REPAIR',          now() - INTERVAL '5 hours'),
    ('90-VW-404', 'Rear bumper scratch repair',  'READY',              now() - INTERVAL '2 days')
) AS v (plate, complaint, status, arrived_at)
JOIN cars car ON car.plate_number = v.plate;
