-- Sample data for development only. Currency, tax and contact details are placeholders.
INSERT INTO hotel (id, name, location, stars, email, phone, currency, tax_rate, time_zone)
SELECT 1, 'StayBase', 'Sample address', 4, 'hotel@example.com', '+000000000', 'USD', 0.1000, 'UTC'
WHERE NOT EXISTS (SELECT 1 FROM hotel);
