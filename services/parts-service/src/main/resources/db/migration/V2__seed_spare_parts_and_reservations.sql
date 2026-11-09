INSERT INTO spare_parts (part_number, name, price, stock_quantity, reserved_quantity) VALUES
    ('ALT-HY-001',   'Alternator assembly',          420.00,  3, 1),
    ('BAT-TRM-002',  'Battery terminal set',          18.50, 25, 1),
    ('BRG-KS-010',   'Front wheel bearing',           95.00,  8, 2),
    ('PNT-VW-404',   'Paint kit, Reflex Silver',     150.00,  2, 1),
    ('BRK-PAD-001',  'Brake pads, front set',         85.00, 12, 0),
    ('BRK-DSC-002',  'Brake disc, front',            120.00,  6, 0),
    ('FLT-OIL-003',  'Oil filter',                    15.00,  0, 0),
    ('OIL-5W30-004', 'Engine oil 5W-30, 4 L',         65.00, 20, 0),
    ('RAD-CLN-005',  'Coolant radiator',             260.00,  3, 0),
    ('SHK-ABS-006',  'Shock absorber, front',        140.00,  4, 0),
    ('SPK-PLG-007',  'Spark plug',                    12.00, 40, 0),
    ('BRK-FLD-008',  'Brake fluid DOT4, 1 L',         18.00, 15, 0),
    ('CLT-ANT-009',  'Coolant antifreeze G12, 5 L',   35.00, 12, 0),
    ('FLT-AIR-010',  'Air filter',                    22.00, 10, 0);

INSERT INTO reservations (visit_id, inspection_id, status, created_at, updated_at) VALUES
    (8,  NULL, 'RESERVED', now() - INTERVAL '20 hours', now() - INTERVAL '20 hours'),
    (10, NULL, 'RESERVED', now() - INTERVAL '4 hours',  now() - INTERVAL '4 hours'),
    (11, NULL, 'RESERVED', now() - INTERVAL '44 hours', now() - INTERVAL '44 hours');

INSERT INTO reservation_lines (reservation_id, part_number, part_name, quantity, unit_price, status)
SELECT r.id, l.part_number, sp.name, l.quantity, sp.price, 'RESERVED'
FROM (VALUES
    (8,  'ALT-HY-001',  1),
    (8,  'BAT-TRM-002', 1),
    (10, 'BRG-KS-010',  2),
    (11, 'PNT-VW-404',  1)
) AS l (visit_id, part_number, quantity)
JOIN reservations r ON r.visit_id = l.visit_id
JOIN spare_parts sp ON sp.part_number = l.part_number;
