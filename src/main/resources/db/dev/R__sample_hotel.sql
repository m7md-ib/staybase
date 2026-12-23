-- Sample data for development only. Currency, tax and contact details are placeholders.
-- The phone number is from the range reserved for examples, so it can never reach a real person.
INSERT INTO hotel (id, name, location, stars, email, phone, currency, tax_rate, time_zone)
SELECT 1, 'فندق المفتاح', 'شارع الجامعة، وسط المدينة', 4, 'hotel@example.com', '+15550100100', 'USD', 0.1000, 'UTC'
WHERE NOT EXISTS (SELECT 1 FROM hotel);

-- Databases made with the first version of this sample.
UPDATE hotel SET name = 'فندق المفتاح', location = 'شارع الجامعة، وسط المدينة', phone = '+15550100100'
WHERE name = 'StayBase' AND location = 'Sample address';
