ALTER TABLE spare_parts
    ADD COLUMN category VARCHAR(30) NOT NULL DEFAULT 'OTHER',
    ADD COLUMN brand    VARCHAR(50);

CREATE INDEX idx_spare_parts_category_brand ON spare_parts (category, brand);

UPDATE spare_parts sp
SET category = c.category,
    brand    = c.brand
FROM (VALUES
    ('ALT-HY-001',   'ELECTRICAL',   'OEM'),
    ('BAT-TRM-002',  'ELECTRICAL',   'Generic'),
    ('BRG-KS-010',   'SUSPENSION',   'OEM'),
    ('PNT-VW-404',   'BODY',         'OEM'),
    ('BRK-PAD-001',  'BRAKE_PADS',   'Generic'),
    ('BRK-DSC-002',  'BRAKE_DISCS',  'Generic'),
    ('FLT-OIL-003',  'OIL_FILTER',   'Generic'),
    ('OIL-5W30-004', 'ENGINE_OIL',   'Generic'),
    ('RAD-CLN-005',  'COOLING',      'OEM'),
    ('SHK-ABS-006',  'SUSPENSION',   'OEM'),
    ('SPK-PLG-007',  'SPARK_PLUG',   'Generic'),
    ('BRK-FLD-008',  'BRAKE_FLUID',  'Generic'),
    ('CLT-ANT-009',  'COOLANT',      'Generic'),
    ('FLT-AIR-010',  'AIR_FILTER',   'Generic'),
    ('BRK-PAD-011',  'BRAKE_PADS',   'Bosch'),
    ('FLT-OIL-013',  'OIL_FILTER',   'MANN-FILTER')
) AS c (part_number, category, brand)
WHERE sp.part_number = c.part_number;

INSERT INTO spare_parts (part_number, name, category, brand, price, stock_quantity, reserved_quantity,
                         min_stock_level, reorder_quantity) VALUES
    ('OIL-CAS-EDGE-530',   'Castrol EDGE 5W-30, 4 L',                   'ENGINE_OIL',         'Castrol',        78.00, 12, 0, 4, 12),
    ('OIL-CAS-MAG-540',    'Castrol Magnatec 5W-40, 4 L',               'ENGINE_OIL',         'Castrol',        62.00, 10, 0, 4, 12),
    ('OIL-MOB-1ESP-530',   'Mobil 1 ESP 5W-30, 4 L',                    'ENGINE_OIL',         'Mobil',          85.00,  8, 0, 3, 10),
    ('OIL-MOB-S3000-540',  'Mobil Super 3000 X1 5W-40, 4 L',            'ENGINE_OIL',         'Mobil',          58.00, 10, 0, 4, 12),
    ('OIL-SHL-HXU-540',    'Shell Helix Ultra 5W-40, 4 L',              'ENGINE_OIL',         'Shell',          70.00, 10, 0, 4, 12),
    ('OIL-SHL-HX8-530',    'Shell Helix HX8 5W-30, 4 L',                'ENGINE_OIL',         'Shell',          60.00,  8, 0, 3, 10),
    ('OIL-LQM-TT4200-530', 'Liqui Moly Top Tec 4200 5W-30, 4 L',        'ENGINE_OIL',         'Liqui Moly',     88.00,  6, 0, 2,  8),
    ('OIL-MOT-8100-540',   'Motul 8100 X-clean 5W-40, 4 L',             'ENGINE_OIL',         'Motul',          82.00,  6, 0, 2,  8),
    ('OIL-TOT-Q9000-540',  'TotalEnergies Quartz 9000 5W-40, 4 L',      'ENGINE_OIL',         'TotalEnergies',  55.00, 10, 0, 4, 12),
    ('ATF-MOB-320',        'Mobil ATF 320, 4 L',                        'TRANSMISSION_FLUID', 'Mobil',          48.00,  6, 0, 2,  6),
    ('ATF-CAS-TMX',        'Castrol Transmax Dex/Merc, 4 L',            'TRANSMISSION_FLUID', 'Castrol',        52.00,  6, 0, 2,  6),
    ('ATF-LQM-1100',       'Liqui Moly Top Tec ATF 1100, 4 L',          'TRANSMISSION_FLUID', 'Liqui Moly',     64.00,  4, 0, 2,  6),
    ('CLT-LQM-KFS12',      'Liqui Moly KFS 12+ antifreeze, 5 L',        'COOLANT',            'Liqui Moly',     38.00,  6, 0, 2,  6),
    ('CLT-CAS-RAD',        'Castrol Radicool SF antifreeze, 5 L',       'COOLANT',            'Castrol',        36.00,  6, 0, 2,  6),
    ('CLT-TOT-GLA',        'TotalEnergies Glacelf Auto Supra, 5 L',     'COOLANT',            'TotalEnergies',  33.00,  6, 0, 2,  6),
    ('BRK-FLD-BOS-DOT4',   'Bosch brake fluid DOT4, 1 L',               'BRAKE_FLUID',        'Bosch',          16.00, 10, 0, 3, 10),
    ('BRK-FLD-ATE-SL6',    'ATE SL.6 brake fluid DOT4, 1 L',            'BRAKE_FLUID',        'ATE',            22.00,  8, 0, 3, 10),
    ('BRK-FLD-CAS-REACT',  'Castrol React Performance DOT4, 1 L',       'BRAKE_FLUID',        'Castrol',        20.00,  8, 0, 3, 10),
    ('FLT-OIL-MAH-OC90',   'Mahle OC 90 oil filter',                    'OIL_FILTER',         'Mahle',          16.00,  8, 0, 3, 10),
    ('FLT-OIL-BOS-P3274',  'Bosch P 3274 oil filter',                   'OIL_FILTER',         'Bosch',          14.00,  8, 0, 3, 10),
    ('FLT-AIR-MAN-C2774',  'MANN-FILTER C 2774 air filter',             'AIR_FILTER',         'MANN-FILTER',    24.00,  6, 0, 2,  6),
    ('FLT-AIR-BOS-S0174',  'Bosch S 0174 air filter',                   'AIR_FILTER',         'Bosch',          21.00,  6, 0, 2,  6),
    ('FLT-CAB-MAN-CUK2939','MANN-FILTER CUK 2939 carbon cabin filter',  'CABIN_FILTER',       'MANN-FILTER',    28.00,  6, 0, 2,  6),
    ('FLT-CAB-BOS-M2023',  'Bosch M 2023 cabin filter',                 'CABIN_FILTER',       'Bosch',          19.00,  6, 0, 2,  6),
    ('FLT-FUE-MAN-WK820',  'MANN-FILTER WK 820 fuel filter',            'FUEL_FILTER',        'MANN-FILTER',    32.00,  4, 0, 2,  4),
    ('FLT-FUE-BOS-F5902',  'Bosch F 5902 fuel filter',                  'FUEL_FILTER',        'Bosch',          29.00,  4, 0, 2,  4),
    ('TBK-GAT-K015',       'Gates PowerGrip timing belt kit',           'TIMING_BELT_KIT',    'Gates',         165.00,  3, 0, 1,  2),
    ('TBK-CON-CT1028',     'ContiTech CT1028K1 timing belt kit',        'TIMING_BELT_KIT',    'ContiTech',     150.00,  3, 0, 1,  2),
    ('TBK-DAY-KTB',        'Dayco KTB timing belt kit',                 'TIMING_BELT_KIT',    'Dayco',         140.00,  2, 0, 1,  2),
    ('TCK-INA-559',        'INA 559 timing chain kit',                  'TIMING_CHAIN_KIT',   'INA',           320.00,  2, 0, 1,  2),
    ('TCK-FEB-30',         'Febi Bilstein timing chain kit',            'TIMING_CHAIN_KIT',   'Febi Bilstein', 280.00,  2, 0, 1,  2),
    ('SPK-NGK-IRIX',       'NGK Iridium IX spark plug',                 'SPARK_PLUG',         'NGK',            18.00, 24, 0, 8, 24),
    ('SPK-BOS-DPL',        'Bosch Double Platinum spark plug',          'SPARK_PLUG',         'Bosch',          15.00, 24, 0, 8, 24),
    ('SPK-DEN-IK20',       'Denso Iridium Power IK20 spark plug',       'SPARK_PLUG',         'Denso',          17.00, 16, 0, 8, 16),
    ('BRK-PAD-BRE-P',      'Brembo front brake pads',                   'BRAKE_PADS',         'Brembo',        118.00,  4, 0, 1,  4),
    ('BRK-PAD-TRW-GDB',    'TRW front brake pads',                      'BRAKE_PADS',         'TRW',            88.00,  4, 0, 1,  4);

INSERT INTO part_suppliers (part_id, supplier_id, price, delivery_days)
SELECT sp.id, s.id, ROUND(sp.price * o.price_factor, 2), s.delivery_days
FROM spare_parts sp
CROSS JOIN suppliers s
JOIN (VALUES
    ('AutoParts Baku',        0.80),
    ('Caspian Motors Supply', 0.70),
    ('EuroParts Import',      0.60)
) AS o (supplier, price_factor) ON o.supplier = s.name
WHERE NOT EXISTS (SELECT 1 FROM part_suppliers ps WHERE ps.part_id = sp.id);
