INSERT INTO mechanics (full_name, specialization) VALUES
    ('Ramil Aliyev',      'ENGINE'),
    ('Kamran Ismayilov',  'ENGINE'),
    ('Farid Huseynov',    'ELECTRICAL'),
    ('Orxan Mammadov',    'ELECTRICAL'),
    ('Vugar Babayev',     'SUSPENSION'),
    ('Samir Guliyev',     'SUSPENSION'),
    ('Elchin Rzayev',     'BODY'),
    ('Anar Hasanov',      'BODY');

INSERT INTO inspections (visit_id, plate_number, complaint, status, inspector_id, started_at, completed_at, updated_at)
SELECT v.visit_id, v.plate, v.complaint, 'COMPLETED', m.id,
       now() - v.ago, now() - v.ago + INTERVAL '45 minutes', now() - v.ago + INTERVAL '45 minutes'
FROM (VALUES
    (8,  '10-HY-321', 'Battery drains overnight',   'Farid Huseynov', INTERVAL '23 hours'),
    (10, '99-KS-808', 'Steering wheel vibration',   'Vugar Babayev',  INTERVAL '4 hours'),
    (11, '90-VW-404', 'Rear bumper scratch repair', 'Elchin Rzayev',  INTERVAL '47 hours')
) AS v (visit_id, plate, complaint, inspector, ago)
JOIN mechanics m ON m.full_name = v.inspector;

INSERT INTO faults (inspection_id, title, description, category, priority, labor_hours, mechanic_id)
SELECT i.id, f.title, f.description, f.category, f.priority, f.hours, m.id
FROM (VALUES
    (8,  'Faulty alternator diode',     'Alternator leaks current when the engine is off', 'ELECTRICAL', 'CRITICAL',    2.50, 'Farid Huseynov'),
    (8,  'Corroded battery terminals',  'White deposits on both terminals',                'ELECTRICAL', 'CAN_WAIT',    0.50, 'Orxan Mammadov'),
    (10, 'Worn front wheel bearings',   'Noise and play in both front hubs',               'SUSPENSION', 'CRITICAL',    3.00, 'Vugar Babayev'),
    (10, 'Wheel balancing required',    'Imbalance on front wheels',                       'SUSPENSION', 'RECOMMENDED', 1.00, 'Samir Guliyev'),
    (11, 'Rear bumper paint damage',    'Deep scratches down to primer',                   'BODY',       'RECOMMENDED', 4.00, 'Elchin Rzayev')
) AS f (visit_id, title, description, category, priority, hours, mechanic)
JOIN inspections i ON i.visit_id = f.visit_id
JOIN mechanics m ON m.full_name = f.mechanic;

INSERT INTO fault_parts (fault_id, part_number, part_name, quantity)
SELECT f.id, p.part_number, p.part_name, p.quantity
FROM (VALUES
    (8,  'Faulty alternator diode',   'ALT-HY-001',  'Alternator assembly',     1),
    (8,  'Corroded battery terminals', 'BAT-TRM-002', 'Battery terminal set',    1),
    (10, 'Worn front wheel bearings', 'BRG-KS-010',  'Front wheel bearing',     2),
    (11, 'Rear bumper paint damage',  'PNT-VW-404',  'Paint kit, Reflex Silver', 1)
) AS p (visit_id, title, part_number, part_name, quantity)
JOIN inspections i ON i.visit_id = p.visit_id
JOIN faults f ON f.inspection_id = i.id AND f.title = p.title;
