-- seed-data.sql
-- Seed data for Rail Ticket Booking System
-- Run after schema.sql
-- Example:
--   mysql -u root -p rail_db < schema.sql
--   mysql -u root -p rail_db < seed-data.sql

-- ----------------------------------------------------------------
-- Users (admin + test users)
-- ----------------------------------------------------------------
-- NOTE: Replace password_hash values with real bcrypt hashes from your code if desired.
INSERT INTO users (name, email, password_hash, phone, role)
VALUES
  ('Admin User', 'admin@railtest.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '9999999999', 'ADMIN'),
  ('Alice Kumar', 'alice@example.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '9876543210', 'USER'),
  ('Bob Singh', 'bob@example.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '9123456780', 'USER'),
  ('Carol Verma', 'carol@example.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '9012345678', 'USER');

-- ----------------------------------------------------------------
-- Trains (explicit train_id assigned for predictable seeding)
-- ----------------------------------------------------------------
INSERT INTO trains (train_id, train_number, name, total_seats, seat_fare)
VALUES
  (1, '12001', 'National Express', 200, 500.00),
  (2, '12002', 'Coastal Express', 180, 420.00),
  (3, '12003', 'Mountain Mail', 150, 350.00),
  (4, '12004', 'Desert Rider', 160, 300.00),
  (5, '12005', 'Eastern Star', 220, 550.00),
  (6, '12006', 'Southern Link', 180, 400.00),
  (7, '12007', 'Silver Line', 200, 450.00),
  (8, '12008', 'River Runner', 140, 320.00),
  (9, '12009', 'Capital Flyer', 250, 600.00),
  (10, '12010', 'Night Cruiser', 120, 280.00);

-- If your trains table has AUTO_INCREMENT beyond 10, MySQL will continue from the next id automatically.
-- ----------------------------------------------------------------
-- Routes: station_code, station_name, station_order, times, distance_km
-- (One route per train; simplified for seeding)
-- ----------------------------------------------------------------

-- Train 1: National Express (1 -> 5)
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (1, 'NDLS', 'New Delhi', 1, NULL, '06:00:00', 0),
  (1, 'KURJ', 'Kurukshetra', 2, '07:30:00', '07:35:00', 130),
  (1, 'SPL', 'Sonepat', 3, '08:10:00', '08:15:00', 170),
  (1, 'ASR', 'Amritsar', 4, '12:30:00', '12:40:00', 450),
  (1, 'JAT', 'Jalandhar', 5, '14:00:00', NULL, 520);

-- Train 2: Coastal Express
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (2, 'MAA', 'Chennai Central', 1, NULL, '05:30:00', 0),
  (2, 'VSKP', 'Visakhapatnam', 2, '11:00:00', '11:10:00', 450),
  (2, 'BZA', 'Vijayawada', 3, '14:30:00', '14:40:00', 600),
  (2, 'NGP', 'Nagpur', 4, '22:00:00', NULL, 1100);

-- Train 3: Mountain Mail
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (3, 'SBC', 'Bengaluru', 1, NULL, '06:15:00', 0),
  (3, 'KNR', 'Kurnool', 2, '09:20:00', '09:30:00', 300),
  (3, 'HYD', 'Hyderabad', 3, '12:10:00', '12:20:00', 520),
  (3, 'NLG', 'Nalgonda', 4, '15:50:00', NULL, 650);

-- Train 4: Desert Rider
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (4, 'JSM', 'Jaisalmer', 1, NULL, '05:45:00', 0),
  (4, 'JDH', 'Jodhpur', 2, '08:30:00', '08:40:00', 200),
  (4, 'BPL', 'Bhopal', 3, '18:10:00', '18:20:00', 800),
  (4, 'INDB', 'Indore', 4, '21:50:00', NULL, 950);

-- Train 5: Eastern Star
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (5, 'SDAH', 'Sealdah', 1, NULL, '07:00:00', 0),
  (5, 'KGP', 'Kharagpur', 2, '10:20:00', '10:30:00', 140),
  (5, 'HWH', 'Howrah', 3, '11:00:00', '11:10:00', 150),
  (5, 'BBS', 'Bhubaneswar', 4, '15:30:00', NULL, 450);

-- Train 6: Southern Link
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (6, 'MAS', 'Chennai Egmore', 1, NULL, '06:00:00', 0),
  (6, 'TVC', 'Thiruvananthapuram', 2, '18:30:00', NULL, 700),
  (6, 'SRR', 'Srirangam', 3, '10:30:00', '10:40:00', 350);

-- Train 7: Silver Line
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (7, 'CSTM', 'Mumbai CST', 1, NULL, '06:30:00', 0),
  (7, 'PUNE', 'Pune', 2, '10:30:00', '10:40:00', 150),
  (7, 'KYN', 'Kalyan', 3, '08:00:00', '08:10:00', 50),
  (7, 'LON', 'Lonavala', 4, '09:30:00', NULL, 95);

-- Train 8: River Runner
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (8, 'GHY', 'Guwahati', 1, NULL, '05:50:00', 0),
  (8, 'NJP', 'New Jalpaiguri', 2, '12:30:00', '12:45:00', 500),
  (8, 'KIR', 'Katihar', 3, '18:00:00', NULL, 650);

-- Train 9: Capital Flyer
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (9, 'NDLS', 'New Delhi', 1, NULL, '06:00:00', 0),
  (9, 'GWL', 'Gwalior', 2, '09:30:00', '09:40:00', 350),
  (9, 'BPL', 'Bhopal', 3, '13:20:00', '13:30:00', 700),
  (9, 'AGA', 'Agra', 4, '15:00:00', NULL, 200);

-- Train 10: Night Cruiser
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (10, 'BCT', 'Mumbai Central', 1, NULL, '22:00:00', 0),
  (10, 'SUR', 'Surat', 2, '01:30:00', '01:35:00', 260),
  (10, 'NAD', 'Ahmedabad', 3, '04:45:00', NULL, 520);

-- ----------------------------------------------------------------
-- Schedules (for each train, create several upcoming dates)
-- Use DATE_ADD(CURDATE(), ...) so dates are always future-based at runtime
-- ----------------------------------------------------------------
-- For readability, we insert 3 schedules per train: +2, +4, +7 days
INSERT INTO schedules (train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status)
VALUES
  -- Train 1 schedules
  (1, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 18:00:00'), 200, 500.00, 'SCHEDULED'),
  (1, DATE_ADD(CURDATE(), INTERVAL 4 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 18:00:00'), 200, 500.00, 'SCHEDULED'),
  (1, DATE_ADD(CURDATE(), INTERVAL 7 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 7 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 7 DAY), ' 18:00:00'), 200, 500.00, 'SCHEDULED'),

  -- Train 2 schedules
  (2, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 05:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 23:00:00'), 180, 420.00, 'SCHEDULED'),
  (2, DATE_ADD(CURDATE(), INTERVAL 5 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), ' 05:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), ' 23:00:00'), 180, 420.00, 'SCHEDULED'),
  (2, DATE_ADD(CURDATE(), INTERVAL 9 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 9 DAY), ' 05:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 9 DAY), ' 23:00:00'), 180, 420.00, 'SCHEDULED'),

  -- Train 3 schedules
  (3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 06:15:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 20:00:00'), 150, 350.00, 'SCHEDULED'),
  (3, DATE_ADD(CURDATE(), INTERVAL 6 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 6 DAY), ' 06:15:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 6 DAY), ' 20:00:00'), 150, 350.00, 'SCHEDULED'),
  (3, DATE_ADD(CURDATE(), INTERVAL 10 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 10 DAY), ' 06:15:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 10 DAY), ' 20:00:00'), 150, 350.00, 'SCHEDULED'),

  -- Train 4 schedules
  (4, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 05:45:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 23:50:00'), 160, 300.00, 'SCHEDULED'),
  (4, DATE_ADD(CURDATE(), INTERVAL 7 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 7 DAY), ' 05:45:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 7 DAY), ' 23:50:00'), 160, 300.00, 'SCHEDULED'),
  (4, DATE_ADD(CURDATE(), INTERVAL 14 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 14 DAY), ' 05:45:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 14 DAY), ' 23:50:00'), 160, 300.00, 'SCHEDULED'),

  -- Train 5 schedules
  (5, DATE_ADD(CURDATE(), INTERVAL 4 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 07:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 19:30:00'), 220, 550.00, 'SCHEDULED'),
  (5, DATE_ADD(CURDATE(), INTERVAL 8 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 8 DAY), ' 07:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 8 DAY), ' 19:30:00'), 220, 550.00, 'SCHEDULED'),
  (5, DATE_ADD(CURDATE(), INTERVAL 12 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 12 DAY), ' 07:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 12 DAY), ' 19:30:00'), 220, 550.00, 'SCHEDULED'),

  -- Train 6 schedules
  (6, DATE_ADD(CURDATE(), INTERVAL 3 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 22:00:00'), 180, 400.00, 'SCHEDULED'),
  (6, DATE_ADD(CURDATE(), INTERVAL 9 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 9 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 9 DAY), ' 22:00:00'), 180, 400.00, 'SCHEDULED'),
  (6, DATE_ADD(CURDATE(), INTERVAL 15 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 15 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 15 DAY), ' 22:00:00'), 180, 400.00, 'SCHEDULED'),

  -- Train 7 schedules
  (7, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 06:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 20:30:00'), 200, 450.00, 'SCHEDULED'),
  (7, DATE_ADD(CURDATE(), INTERVAL 5 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), ' 06:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), ' 20:30:00'), 200, 450.00, 'SCHEDULED'),
  (7, DATE_ADD(CURDATE(), INTERVAL 11 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 11 DAY), ' 06:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 11 DAY), ' 20:30:00'), 200, 450.00, 'SCHEDULED'),

  -- Train 8 schedules
  (8, DATE_ADD(CURDATE(), INTERVAL 4 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 05:50:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 4 DAY), ' 21:00:00'), 140, 320.00, 'SCHEDULED'),
  (8, DATE_ADD(CURDATE(), INTERVAL 10 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 10 DAY), ' 05:50:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 10 DAY), ' 21:00:00'), 140, 320.00, 'SCHEDULED'),
  (8, DATE_ADD(CURDATE(), INTERVAL 17 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 17 DAY), ' 05:50:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 17 DAY), ' 21:00:00'), 140, 320.00, 'SCHEDULED'),

  -- Train 9 schedules
  (9, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 16:30:00'), 250, 600.00, 'SCHEDULED'),
  (9, DATE_ADD(CURDATE(), INTERVAL 6 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 6 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 6 DAY), ' 16:30:00'), 250, 600.00, 'SCHEDULED'),
  (9, DATE_ADD(CURDATE(), INTERVAL 13 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 13 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 13 DAY), ' 16:30:00'), 250, 600.00, 'SCHEDULED'),

  -- Train 10 schedules (night)
  (10, DATE_ADD(CURDATE(), INTERVAL 1 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 1 DAY), ' 22:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 04:45:00'), 120, 280.00, 'SCHEDULED'),
  (10, DATE_ADD(CURDATE(), INTERVAL 5 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), ' 22:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 6 DAY), ' 04:45:00'), 120, 280.00, 'SCHEDULED'),
  (10, DATE_ADD(CURDATE(), INTERVAL 8 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 8 DAY), ' 22:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 9 DAY), ' 04:45:00'), 120, 280.00, 'SCHEDULED';

-- ----------------------------------------------------------------
-- Example bookings & payments (small set to test flows)
-- Note: bookings will get a PNR from the trigger in schema.sql
-- ----------------------------------------------------------------
-- Booking: Alice books 2 seats on Train 1 (first schedule for train 1)
INSERT INTO bookings (user_id, train_id, schedule_id, source_station_code, dest_station_code, seats_booked, fare_per_seat, fare_total, status)
VALUES
  (2, 1, (SELECT schedule_id FROM schedules WHERE train_id = 1 ORDER BY travel_date LIMIT 1), 'NDLS', 'JAT', 2, 500.00, 1000.00, 'CONFIRMED');

-- Payment for Alice's booking
INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at)
VALUES
  ((SELECT booking_id FROM bookings WHERE user_id = 2 ORDER BY booked_at DESC LIMIT 1), 1000.00, 'CARD', 'SEED-TXN-1001', 'SUCCESS', NOW());

-- Booking: Bob books 1 seat on Train 2 (first schedule for train 2)
INSERT INTO bookings (user_id, train_id, schedule_id, source_station_code, dest_station_code, seats_booked, fare_per_seat, fare_total, status)
VALUES
  (3, 2, (SELECT schedule_id FROM schedules WHERE train_id = 2 ORDER BY travel_date LIMIT 1), 'MAA', 'NGP', 1, 420.00, 420.00, 'CONFIRMED');

INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at)
VALUES
  ((SELECT booking_id FROM bookings WHERE user_id = 3 ORDER BY booked_at DESC LIMIT 1), 420.00, 'UPI', 'SEED-TXN-1002', 'SUCCESS', NOW());

-- Booking: Carol books 3 seats on Train 9 (first schedule)
INSERT INTO bookings (user_id, train_id, schedule_id, source_station_code, dest_station_code, seats_booked, fare_per_seat, fare_total, status)
VALUES
  (4, 9, (SELECT schedule_id FROM schedules WHERE train_id = 9 ORDER BY travel_date LIMIT 1), 'NDLS', 'BPL', 3, 600.00, 1800.00, 'CONFIRMED');

INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at)
VALUES
  ((SELECT booking_id FROM bookings WHERE user_id = 4 ORDER BY booked_at DESC LIMIT 1), 1800.00, 'CARD', 'SEED-TXN-1003', 'SUCCESS', NOW());

-- ----------------------------------------------------------------
-- Optional: small adjustments to schedules' available_seats to reflect seeded bookings
-- (decrement available_seats for schedules that received bookings above)
-- ----------------------------------------------------------------
UPDATE schedules s
JOIN (
  -- compute booked seats per schedule from bookings table (seeded above)
  SELECT schedule_id, SUM(seats_booked) AS seats_booked_sum
  FROM bookings
  GROUP BY schedule_id
) b ON s.schedule_id = b.schedule_id
SET s.available_seats = GREATEST(s.available_seats - b.seats_booked_sum, 0);

-- ----------------------------------------------------------------
-- End of seed-data.sql
-- ----------------------------------------------------------------
