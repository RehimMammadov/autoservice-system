INSERT INTO part_suppliers (part_id, supplier_id, price, delivery_days)
SELECT sp.id, s.id, ROUND(sp.price * 0.75, 2), s.delivery_days
FROM spare_parts sp
JOIN suppliers s ON s.id = sp.supplier_id
WHERE NOT EXISTS (
    SELECT 1 FROM part_suppliers ps WHERE ps.part_id = sp.id AND ps.supplier_id = sp.supplier_id
);
