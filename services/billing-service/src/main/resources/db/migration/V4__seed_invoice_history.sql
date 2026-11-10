WITH clients (ci, name, phone, email, visits, plate, vin, car, year, mileage, fuel, volume, power) AS (VALUES
    (0, 'Elvin Aliyev',   '+994501112233', 'elvin.aliyev@example.com',   6, '10-TY-777', 'JTNB11HK103456789', 'Toyota Camry',    2019, 76000,  'HYBRID', 2.5, 218),
    (1, 'Leyla Hasanova', '+994552223344', 'leyla.hasanova@example.com', 2, '90-BM-505', 'WBAKS410X00C12345', 'BMW X5',          2020, 94000,  'DIESEL', 3.0, 286),
    (2, 'Murad Guliyev',  '+994703334455', 'murad.guliyev@example.com',  2, '77-MB-212', 'WDD2130421A123456', 'Mercedes E200',   2018, 129000, 'PETROL', 2.0, 184),
    (3, 'Nigar Mammadli', '+994514445566', 'nigar.mammadli@example.com', 1, '99-KS-808', 'U5YPG81ABML123456', 'Kia Sportage',    2022, 26000,  'DIESEL', 2.0, 185),
    (4, 'Tural Huseynov', '+994775556677', 'tural.huseynov@example.com', 1, '10-LD-111', 'XTAGFL110KY123456', 'Lada Vesta',      2020, 59000,  'PETROL', 1.6, 106)
),
faults (fi, title, details, hours, part_number, part_name, price, qty) AS (VALUES
    (0, 'Brake pads worn',           'CRITICAL · SUSPENSION · Vugar Babayev',      1.50, 'BRK-PAD-001',  'Brake pads, front set',       85.00,  1),
    (1, 'Engine oil service',        'RECOMMENDED · ENGINE · Ramil Aliyev',        0.50, 'OIL-5W30-004', 'Engine oil 5W-30, 4 L',       65.00,  1),
    (2, 'Air filter clogged',        'CAN_WAIT · ENGINE · Kamran Ismayilov',       0.25, 'FLT-AIR-010',  'Air filter',                  22.00,  1),
    (3, 'Worn front wheel bearings', 'CRITICAL · SUSPENSION · Samir Guliyev',      3.00, 'BRG-KS-010',   'Front wheel bearing',         95.00,  2),
    (4, 'Shock absorber leaking',    'RECOMMENDED · SUSPENSION · Vugar Babayev',   2.00, 'SHK-ABS-006',  'Shock absorber, front',       140.00, 2),
    (5, 'Spark plugs worn',          'RECOMMENDED · ENGINE · Ramil Aliyev',        1.00, 'SPK-PLG-007',  'Spark plug',                  12.00,  4),
    (6, 'Brake fluid replacement',   'RECOMMENDED · SUSPENSION · Samir Guliyev',   0.75, 'BRK-FLD-008',  'Brake fluid DOT4, 1 L',       18.00,  2),
    (7, 'Coolant leak',              'CRITICAL · ENGINE · Kamran Ismayilov',       2.00, 'CLT-ANT-009',  'Coolant antifreeze G12, 5 L', 35.00,  1)
),
series AS (
    SELECT i,
           i % 5                                                                    AS ci,
           (i * 3) % 8                                                              AS fa,
           CASE WHEN i % 3 = 0 THEN NULL ELSE (i * 5 + 1) % 8 END                   AS fb,
           'Bay ' || (i % 6 + 1)                                                    AS bay,
           date_trunc('hour', now()) - (62 - 2 * i) * INTERVAL '1 day'
               + (i % 5) * INTERVAL '1 hour'                                        AS arrived_at,
           (2 + (i * 7) % 22) * INTERVAL '1 hour'                                   AS duration,
           (ARRAY ['CASH', 'CARD', 'TRANSFER'])[i % 3 + 1]                          AS method
    FROM generate_series(1, 30) AS i
),
totals AS (
    SELECT s.*,
           c.name, c.phone, c.email, c.visits, c.plate, c.vin, c.car, c.year, c.mileage + s.i * 40 AS mileage,
           c.fuel, c.volume, c.power,
           a.title AS a_title, a.details AS a_details, a.hours AS a_hours,
           a.part_number AS a_part, a.part_name AS a_part_name, a.price AS a_price, a.qty AS a_qty,
           b.title AS b_title, b.details AS b_details, b.hours AS b_hours,
           b.part_number AS b_part, b.part_name AS b_part_name, b.price AS b_price, b.qty AS b_qty,
           a.hours + COALESCE(b.hours, 0)                                               AS labor_hours,
           a.price * a.qty + COALESCE(b.price * b.qty, 0)                               AS parts_total,
           (a.hours + COALESCE(b.hours, 0)) * 40 + a.price * a.qty + COALESCE(b.price * b.qty, 0) AS subtotal,
           CASE WHEN c.visits >= 6 THEN 10.00 ELSE 0.00 END                             AS discount_percent,
           'INV-' || lpad((9000 + s.i)::TEXT, 6, '0')                                   AS number
    FROM series s
    JOIN clients c ON c.ci = s.ci
    JOIN faults a ON a.fi = s.fa
    LEFT JOIN faults b ON b.fi = s.fb
),
docs AS (
    INSERT INTO billing_documents (kind, number, visit_id, status, client_name, client_phone, client_email,
                                   client_visits, plate_number, vin, car, manufacture_year, mileage, fuel_type,
                                   engine_volume, engine_power, complaint, bay_name, arrived_at, inspector, ready_by,
                                   labor_rate, labor_hours, labor_total, parts_total, subtotal, discount_percent,
                                   discount_amount, total, paid_amount, currency, issued_at, paid_at, updated_at)
    SELECT 'INVOICE', t.number, 9000 + t.i, 'PAID', t.name, t.phone, t.email, t.visits, t.plate, t.vin, t.car,
           t.year, t.mileage, t.fuel, t.volume, t.power, t.a_title, t.bay, t.arrived_at, 'Ramil Aliyev',
           t.arrived_at + t.duration, 40.00, t.labor_hours, t.labor_hours * 40, t.parts_total, t.subtotal,
           t.discount_percent, ROUND(t.subtotal * t.discount_percent / 100, 2),
           t.subtotal - ROUND(t.subtotal * t.discount_percent / 100, 2),
           t.subtotal - ROUND(t.subtotal * t.discount_percent / 100, 2),
           'AZN', t.arrived_at + t.duration, t.arrived_at + t.duration + (t.i % 4) * INTERVAL '1 hour',
           t.arrived_at + t.duration + (t.i % 4) * INTERVAL '1 hour'
    FROM totals t
    RETURNING id, number, total, paid_at
),
lines AS (
    INSERT INTO billing_lines (document_id, line_no, type, reference, description, details, quantity, unit_price,
                               amount, charged, note)
    SELECT d.id, l.line_no, l.type, l.reference, l.description, l.details, l.quantity, l.unit_price, l.amount, TRUE,
           l.note
    FROM docs d
    JOIN totals t ON t.number = d.number
    CROSS JOIN LATERAL (VALUES
        (0, 'WORK', 'FAULT-A', t.a_title, t.a_details, t.a_hours, 40.00, t.a_hours * 40, 'Approved'),
        (1, 'PART', t.a_part, t.a_part_name, NULL, t.a_qty::NUMERIC, t.a_price, t.a_price * t.a_qty, 'Used'),
        (2, 'WORK', 'FAULT-B', t.b_title, t.b_details, t.b_hours, 40.00, t.b_hours * 40, 'Approved'),
        (3, 'PART', t.b_part, t.b_part_name, NULL, t.b_qty::NUMERIC, t.b_price, t.b_price * t.b_qty, 'Used')
    ) AS l (line_no, type, reference, description, details, quantity, unit_price, amount, note)
    WHERE l.description IS NOT NULL
)
INSERT INTO payments (document_id, amount, method, paid_at)
SELECT d.id, d.total, t.method, d.paid_at
FROM docs d
JOIN totals t ON t.number = d.number;
