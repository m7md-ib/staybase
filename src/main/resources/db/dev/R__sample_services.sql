-- Sample room service list for development only. Added once, to a hotel that has no items yet.
SET @first_run = NOT EXISTS (SELECT 1 FROM service_item);

INSERT INTO service_item (category, name_en, name_ar, price)
SELECT * FROM (VALUES
  ROW('FOOD', 'Breakfast', 'فطور', 8), ROW('FOOD', 'Chicken sandwich', 'ساندويش دجاج', 6),
  ROW('FOOD', 'Tea', 'شاي', 1.5), ROW('FOOD', 'Water', 'ماء', 1),
  ROW('CLEANING', 'Room cleaning', 'تنظيف الغرفة', 0),
  ROW('LAUNDRY', 'Shirt, washed and ironed', 'قميص، غسيل وكوي', 3), ROW('LAUNDRY', 'Trousers, washed and ironed', 'بنطلون، غسيل وكوي', 4),
  ROW('EXTRA', 'Extra pillow', 'مخدة إضافية', 0), ROW('EXTRA', 'Extra bed', 'سرير إضافي', 15)
) AS sample (category, en, ar, price)
WHERE @first_run;
