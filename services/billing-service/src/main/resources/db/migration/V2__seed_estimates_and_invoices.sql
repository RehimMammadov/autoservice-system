INSERT INTO billing_documents (kind, number, visit_id, status, client_name, client_phone, client_email, client_visits,
                               plate_number, vin, car, manufacture_year, mileage, fuel_type, engine_volume,
                               engine_power, complaint, labor_rate, labor_hours, labor_total, parts_total, total,
                               currency, issued_at, updated_at)
VALUES
    ('ESTIMATE', 'EST-000008', 8, 'ISSUED', 'Murad Guliyev', '+994703334455', 'murad.guliyev@example.com', 2,
     '10-HY-321', 'KMHD841CBMU123456', 'Hyundai Elantra', 2021, 45200, 'PETROL', 1.6, 128,
     'Battery drains overnight', 40.00, 3.00, 120.00, 438.50, 558.50, 'AZN',
     now() - INTERVAL '20 hours', now() - INTERVAL '20 hours'),
    ('ESTIMATE', 'EST-000010', 10, 'ISSUED', 'Nigar Mammadli', '+994514445566', 'nigar.mammadli@example.com', 1,
     '99-KS-808', 'U5YPG81ABML123456', 'Kia Sportage', 2022, 28700, 'DIESEL', 2.0, 185,
     'Steering wheel vibration', 40.00, 4.00, 160.00, 190.00, 350.00, 'AZN',
     now() - INTERVAL '4 hours', now() - INTERVAL '4 hours'),
    ('ESTIMATE', 'EST-000011', 11, 'ISSUED', 'Tural Huseynov', '+994775556677', 'tural.huseynov@example.com', 1,
     '90-VW-404', 'WVWZZZ3CZWE123456', 'Volkswagen Passat', 2017, 154000, 'PETROL', 1.8, 180,
     'Rear bumper scratch repair', 40.00, 4.00, 160.00, 150.00, 310.00, 'AZN',
     now() - INTERVAL '44 hours', now() - INTERVAL '44 hours'),
    ('INVOICE', 'INV-000011', 11, 'UNPAID', 'Tural Huseynov', '+994775556677', 'tural.huseynov@example.com', 1,
     '90-VW-404', 'WVWZZZ3CZWE123456', 'Volkswagen Passat', 2017, 154000, 'PETROL', 1.8, 180,
     'Rear bumper scratch repair', 40.00, 4.00, 160.00, 150.00, 310.00, 'AZN',
     now() - INTERVAL '30 hours', now() - INTERVAL '30 hours');

INSERT INTO billing_lines (document_id, line_no, type, reference, description, details, quantity, unit_price, amount,
                           charged, note)
SELECT d.id, l.line_no, l.type, l.reference, l.description, l.details, l.quantity, l.unit_price, l.amount, TRUE,
       l.note
FROM (VALUES
    ('EST-000008', 0, 'WORK', 'FAULT-1', 'Faulty alternator diode', 'CRITICAL · ELECTRICAL · Farid Huseynov', 2.50, 40.00, 100.00, 'Approved'),
    ('EST-000008', 1, 'WORK', 'FAULT-2', 'Corroded battery terminals', 'CAN_WAIT · ELECTRICAL · Orxan Mammadov', 0.50, 40.00, 20.00, 'Approved'),
    ('EST-000008', 2, 'PART', 'ALT-HY-001', 'Alternator assembly', NULL, 1, 420.00, 420.00, 'Reserved'),
    ('EST-000008', 3, 'PART', 'BAT-TRM-002', 'Battery terminal set', NULL, 1, 18.50, 18.50, 'Reserved'),
    ('EST-000010', 0, 'WORK', 'FAULT-3', 'Worn front wheel bearings', 'CRITICAL · SUSPENSION · Vugar Babayev', 3.00, 40.00, 120.00, 'Approved'),
    ('EST-000010', 1, 'WORK', 'FAULT-4', 'Wheel balancing required', 'RECOMMENDED · SUSPENSION · Samir Guliyev', 1.00, 40.00, 40.00, 'Approved'),
    ('EST-000010', 2, 'PART', 'BRG-KS-010', 'Front wheel bearing', NULL, 2, 95.00, 190.00, 'Reserved'),
    ('EST-000011', 0, 'WORK', 'FAULT-5', 'Rear bumper paint damage', 'RECOMMENDED · BODY · Elchin Rzayev', 4.00, 40.00, 160.00, 'Approved'),
    ('EST-000011', 1, 'PART', 'PNT-VW-404', 'Paint kit, Reflex Silver', NULL, 1, 150.00, 150.00, 'Reserved'),
    ('INV-000011', 0, 'WORK', 'FAULT-5', 'Rear bumper paint damage', 'RECOMMENDED · BODY · Elchin Rzayev', 4.00, 40.00, 160.00, 'Approved'),
    ('INV-000011', 1, 'PART', 'PNT-VW-404', 'Paint kit, Reflex Silver', NULL, 1, 150.00, 150.00, 'Consumed')
) AS l (number, line_no, type, reference, description, details, quantity, unit_price, amount, note)
JOIN billing_documents d ON d.number = l.number;
