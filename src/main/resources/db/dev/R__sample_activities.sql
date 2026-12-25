-- Sample activities for development only, with sessions for two weeks. Added once, to a hotel that has none yet.
SET @first_run = NOT EXISTS (SELECT 1 FROM activity);

INSERT INTO activity (kind, name_en, name_ar, description_en, description_ar, price)
SELECT * FROM (VALUES
  ROW('GYM', 'Gym', 'النادي الرياضي', 'Weights and treadmills. Bring sports shoes.', 'أوزان وأجهزة جري. أحضر حذاء رياضيًا.', 0),
  ROW('POOL', 'Pool', 'المسبح', 'Heated indoor pool.', 'مسبح داخلي مدفأ.', 0),
  ROW('SPA', 'Massage', 'مساج', '45 minutes with a therapist.', '45 دقيقة مع مختص.', 30),
  ROW('TOUR', 'Old town tour', 'جولة في البلدة القديمة', 'On foot with a guide. Meet in the lobby.', 'مشيًا مع مرشد. اللقاء في بهو الفندق.', 12)
) AS sample (kind, en, ar, details_en, details_ar, price)
WHERE @first_run;

INSERT INTO activity_session (activity_id, starts_at, ends_at, capacity)
WITH RECURSIVE days (day) AS (
  SELECT CURRENT_DATE UNION ALL SELECT day + INTERVAL 1 DAY FROM days WHERE day < CURRENT_DATE + INTERVAL 13 DAY)
SELECT a.id, TIMESTAMP(d.day, t.starts), TIMESTAMP(d.day, t.ends), t.places
FROM days d
CROSS JOIN (VALUES
  ROW('GYM', '18:00:00', '19:00:00', 10), ROW('POOL', '16:00:00', '17:30:00', 12),
  ROW('SPA', '11:00:00', '11:45:00', 1), ROW('SPA', '17:00:00', '17:45:00', 1),
  ROW('TOUR', '09:00:00', '11:30:00', 8)) AS t (kind, starts, ends, places)
JOIN activity a ON a.kind = t.kind
WHERE @first_run;
