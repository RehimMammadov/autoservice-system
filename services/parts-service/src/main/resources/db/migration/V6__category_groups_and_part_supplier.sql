UPDATE spare_parts SET category = 'TIMING_KITS' WHERE category IN ('TIMING_BELT_KIT', 'TIMING_CHAIN_KIT');

UPDATE spare_parts sp
SET category = c.category
FROM (VALUES
    ('ALT-HY-001',  'ALTERNATORS'),
    ('BAT-TRM-002', 'WIRING_CONNECTORS'),
    ('BRG-KS-010',  'WHEEL_BEARINGS_HUBS'),
    ('SHK-ABS-006', 'SHOCK_ABSORBERS'),
    ('RAD-CLN-005', 'RADIATORS'),
    ('PNT-VW-404',  'OTHER')
) AS c (part_number, category)
WHERE sp.part_number = c.part_number;

UPDATE spare_parts SET category = 'OTHER' WHERE category IN ('SUSPENSION', 'ELECTRICAL', 'COOLING', 'BODY');

ALTER TABLE spare_parts ADD COLUMN supplier_id BIGINT REFERENCES suppliers (id) ON DELETE SET NULL;

CREATE INDEX idx_spare_parts_supplier ON spare_parts (supplier_id);

INSERT INTO suppliers (name, delivery_days) VALUES
    ('ZZ Motors',                1),
    ('Sassi',                    1),
    ('EuroParts Import',         7),
    ('Caspian Motors Supply',    3),
    ('Motul Azerbaijan',         2),
    ('Liqui Moly Azerbaijan',    2),
    ('Castrol Azerbaijan',       2),
    ('Mobil Azerbaijan',         2),
    ('Shell Azerbaijan',         2),
    ('TotalEnergies Azerbaijan', 2)
ON CONFLICT (name) DO NOTHING;

UPDATE spare_parts sp
SET supplier_id = s.id
FROM suppliers s
WHERE s.name = sp.brand || ' Azerbaijan'
  AND sp.brand IN ('Motul', 'Liqui Moly', 'Castrol', 'Mobil', 'Shell', 'TotalEnergies');

UPDATE spare_parts sp
SET supplier_id = s.id
FROM suppliers s
WHERE s.name = 'Sassi'
  AND sp.brand = 'MANN-FILTER';

WITH general AS (
    SELECT id, row_number() OVER (ORDER BY array_position(ARRAY['ZZ Motors', 'EuroParts Import', 'Caspian Motors Supply'], name)) - 1 AS position,
           count(*) OVER () AS total
    FROM suppliers
    WHERE name IN ('ZZ Motors', 'EuroParts Import', 'Caspian Motors Supply')
), parts AS (
    SELECT id, row_number() OVER (ORDER BY id) - 1 AS position
    FROM spare_parts
    WHERE supplier_id IS NULL
)
UPDATE spare_parts sp
SET supplier_id = g.id
FROM parts p
JOIN general g ON g.position = p.position % g.total
WHERE sp.id = p.id;

INSERT INTO part_suppliers (part_id, supplier_id, price, delivery_days)
SELECT sp.id, s.id, ROUND(sp.price * 0.75, 2), s.delivery_days
FROM spare_parts sp
JOIN suppliers s ON s.id = sp.supplier_id
WHERE NOT EXISTS (
    SELECT 1 FROM part_suppliers ps WHERE ps.part_id = sp.id AND ps.supplier_id = sp.supplier_id
);
