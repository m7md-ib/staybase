-- Sample rooms and seasons for development only. Added once, to a hotel that has no room types yet.
SET @first_run = NOT EXISTS (SELECT 1 FROM room_type);

INSERT INTO room_type (name_en, name_ar)
SELECT * FROM (VALUES ROW('Single', 'مفردة'), ROW('Double', 'مزدوجة'), ROW('Suite', 'جناح')) AS sample (en, ar)
WHERE @first_run;

INSERT INTO room (room_number, room_type_id, floor, capacity, price_per_night, status)
SELECT sample.number, t.id, sample.floor, sample.capacity, sample.price, sample.status
FROM (VALUES
  ROW('101', 'Single', 1, 1, 40, 'AVAILABLE'), ROW('102', 'Single', 1, 1, 40, 'AVAILABLE'),
  ROW('103', 'Double', 1, 2, 60, 'NEEDS_CLEANING'), ROW('104', 'Double', 1, 2, 60, 'AVAILABLE'),
  ROW('201', 'Double', 2, 2, 65, 'AVAILABLE'), ROW('202', 'Double', 2, 2, 65, 'AVAILABLE'),
  ROW('203', 'Double', 2, 3, 75, 'OUT_OF_SERVICE'), ROW('204', 'Double', 2, 3, 75, 'AVAILABLE'),
  ROW('301', 'Suite', 3, 4, 120, 'AVAILABLE'), ROW('302', 'Suite', 3, 4, 120, 'AVAILABLE')
) AS sample (number, type, floor, capacity, price, status)
JOIN room_type t ON t.name_en = sample.type
WHERE @first_run;

INSERT INTO seasonal_rate (room_type_id, name, first_night, last_night, multiplier)
SELECT t.id, 'Summer 2027', '2027-07-01', '2027-08-31', 1.2 FROM room_type t WHERE @first_run;
