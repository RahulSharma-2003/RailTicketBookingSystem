-- schema.sql
-- Rail Ticket Booking System
-- MySQL (8.x) / InnoDB / utf8mb4
-- Run: mysql -u root -p < schema.sql
-- Use your DB - replace railwaydb with your database name if different
CREATE DATABASE IF NOT EXISTS `railwaydb` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `railwaydb`;

SET @@foreign_key_checks = 0;

-- Drop tables if they exist (drop in FK order)
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS schedules;
DROP TABLE IF EXISTS routes;
DROP TABLE IF EXISTS trains;
DROP TABLE IF EXISTS users;

SET @@foreign_key_checks = 1;


-- -----------------------------------------------------
-- users: application users (customers and admins)
-- -----------------------------------------------------
CREATE TABLE users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  phone VARCHAR(30),
  role ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- -----------------------------------------------------
-- trains: basic train metadata
-- -----------------------------------------------------
CREATE TABLE trains (
  train_id INT AUTO_INCREMENT PRIMARY KEY,
  train_number VARCHAR(20) NOT NULL UNIQUE,
  name VARCHAR(200) NOT NULL,
  total_seats INT NOT NULL DEFAULT 0,
  seat_fare DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_train_number (train_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- -----------------------------------------------------
-- routes: ordered list of stations for each train
-- station_order defines the sequence along the route (starting from 1)
-- -----------------------------------------------------
CREATE TABLE routes (
  route_id INT AUTO_INCREMENT PRIMARY KEY,
  train_id INT NOT NULL,
  station_code VARCHAR(30) NOT NULL,
  station_name VARCHAR(200) NOT NULL,
  station_order INT NOT NULL,
  arrival_time TIME NULL,
  departure_time TIME NULL,
  distance_km INT DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_routes_train FOREIGN KEY (train_id) REFERENCES trains(train_id) ON DELETE CASCADE,
  UNIQUE KEY uk_train_station_order (train_id, station_order),
  UNIQUE KEY uk_train_station (train_id, station_code),
  INDEX idx_train_station (train_id, station_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- -----------------------------------------------------
-- schedules: concrete runs of a train on a particular date
-- available_seats should be managed by application (transactionally)
-- -----------------------------------------------------
CREATE TABLE schedules (
  schedule_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  train_id INT NOT NULL,
  travel_date DATE NOT NULL,
  departure_datetime DATETIME NULL,
  arrival_datetime DATETIME NULL,
  available_seats INT NOT NULL DEFAULT 0,
  seat_fare DECIMAL(10,2) NULL,
  status ENUM('SCHEDULED','CANCELLED','COMPLETED') NOT NULL DEFAULT 'SCHEDULED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_schedules_train FOREIGN KEY (train_id) REFERENCES trains(train_id) ON DELETE CASCADE,
  UNIQUE KEY uk_train_date (train_id, travel_date),
  INDEX idx_schedule_date (travel_date),
  INDEX idx_train_travel_date (train_id, travel_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- -----------------------------------------------------
-- bookings: user bookings (one row per booking; can be multi-seat)
-- pnr is generated via trigger below (simple format)
-- -----------------------------------------------------
CREATE TABLE bookings (
  booking_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  pnr VARCHAR(30) AS (CONCAT('PNR', LPAD(booking_id, 8, '0'))) STORED,
  user_id INT NOT NULL,
  train_id INT NOT NULL,
  schedule_id BIGINT NOT NULL,
  source_station_code VARCHAR(30) NOT NULL,
  dest_station_code VARCHAR(30) NOT NULL,
  seats_booked INT NOT NULL DEFAULT 1,
  fare_per_seat DECIMAL(10,2) NOT NULL,
  fare_total DECIMAL(12,2) NOT NULL,
  status ENUM('CONFIRMED','CANCELLED','FAILED','REFUNDED') NOT NULL DEFAULT 'CONFIRMED',
  booked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  cancelled_at TIMESTAMP NULL DEFAULT NULL,
  remarks VARCHAR(500) DEFAULT NULL,
  CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_bookings_train FOREIGN KEY (train_id) REFERENCES trains(train_id) ON DELETE RESTRICT,
  CONSTRAINT fk_bookings_schedule FOREIGN KEY (schedule_id) REFERENCES schedules(schedule_id) ON DELETE RESTRICT,
  INDEX idx_user_bookings (user_id),
  INDEX idx_pnr (pnr),
  INDEX idx_schedule (schedule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Trigger: generate a PNR after insert (format: PNR + zero-padded booking_id)
-- NOTE: This AFTER INSERT issues an UPDATE to set the PNR. This is straightforward and safe for demo purposes.
--DELIMITER $$
--CREATE TRIGGER trg_bookings_after_insert
--AFTER INSERT ON bookings
--FOR EACH ROW
--BEGIN
  -- Only update if PNR not provided (avoid overwriting custom PNR)
  --IF (NEW.pnr IS NULL OR NEW.pnr = '') THEN
    -- Use a single UPDATE statement targeting the newly inserted row.
    --UPDATE bookings
    --SET pnr = CONCAT('PNR', LPAD(NEW.booking_id, 8, '0'))
    --WHERE booking_id = NEW.booking_id;
  --END IF;
--END$$
--DELIMITER ;


-- -----------------------------------------------------
-- payments: optional / simulated payment records
-- -----------------------------------------------------
CREATE TABLE payments (
  payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_id BIGINT NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  payment_method VARCHAR(50) NOT NULL,
  provider_reference VARCHAR(200) DEFAULT NULL,
  status ENUM('PENDING','SUCCESS','FAILED','REFUNDED') NOT NULL DEFAULT 'PENDING',
  paid_at TIMESTAMP NULL DEFAULT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings(booking_id) ON DELETE CASCADE,
  INDEX idx_payment_booking (booking_id),
  INDEX idx_payment_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- -----------------------------------------------------
-- sample seed data (minimal) — useful for local testing
-- -----------------------------------------------------
-- Admin user (password hash is example: bcrypt of 'admin123' - replace with your own hash)
INSERT INTO users (name, email, password_hash, phone, role)
VALUES
  ('Admin User', 'admin@example.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '9999999999', 'ADMIN'),
  ('Test User', 'user@example.com', '$2a$10$7Qe8J3k1mQmzCk1h2hK1OuJvVQ2b9eYfJ7cV6eQ9Gf1xBzD7Qr1qG', '8888888888', 'USER');

-- Trains
INSERT INTO trains (train_number, name, total_seats, seat_fare)
VALUES
  ('12345', 'Express One', 200, 500.00),
  ('54321', 'Coastal Express', 150, 350.00);

-- Routes for train 12345
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (1, 'NDLS', 'New Delhi', 1, NULL, '06:00:00', 0),
  (1, 'AGC', 'Agra Cantt', 2, '08:00:00', '08:10:00', 200),
  (1, 'BPL', 'Bhopal', 3, '12:30:00', '12:40:00', 650),
  (1, 'NGP', 'Nagpur', 4, '18:20:00', '18:30:00', 1100);

-- Routes for train 54321
INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km)
VALUES
  (2, 'MAA', 'Chennai Central', 1, NULL, '05:30:00', 0),
  (2, 'VSKP', 'Visakhapatnam', 2, '11:00:00', '11:10:00', 500),
  (2, 'BZA', 'Vijayawada', 3, '14:30:00', '14:40:00', 600),
  (2, 'BCT', 'Mumbai Central', 4, '23:50:00', NULL, 1250);

-- Schedules (two future dates) - uses CURDATE() so these stay relative to current date
INSERT INTO schedules (train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status)
VALUES
  (1, DATE_ADD(CURDATE(), INTERVAL 2 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 06:00:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 2 DAY), ' 23:30:00'), 200, 500.00, 'SCHEDULED'),
  (2, DATE_ADD(CURDATE(), INTERVAL 3 DAY), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 05:30:00'), CONCAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), ' 23:50:00'), 150, 350.00, 'SCHEDULED');

-- Example booking (will get PNR from trigger)
INSERT INTO bookings (user_id, train_id, schedule_id, source_station_code, dest_station_code, seats_booked, fare_per_seat, fare_total, status)
VALUES
  (2, 1, 1, 'NDLS', 'NGP', 2, 500.00, 1000.00, 'CONFIRMED');

-- Example payment for the booking
INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at)
VALUES
  (1, 1000.00, 'CARD', 'TEST-TXN-0001', 'SUCCESS', NOW());


-- -----------------------------------------------------
-- Helpful views (optional)
-- -----------------------------------------------------
-- View: schedule availability with train info
CREATE OR REPLACE VIEW v_schedule_info AS
SELECT s.schedule_id, s.train_id, t.train_number, t.name AS train_name,
       s.travel_date, s.departure_datetime, s.arrival_datetime,
       s.available_seats, COALESCE(s.seat_fare, t.seat_fare) AS effective_fare, s.status
FROM schedules s
JOIN trains t ON s.train_id = t.train_id;


-- -----------------------------------------------------
-- Notes:
-- - Manage seat decrementing/incrementing within application logic using DB transactions.
-- - Use SELECT ... FOR UPDATE on schedules when reserving seats to avoid race conditions.
-- - Consider adding audit tables for changes (optional).
-- - Replace sample bcrypt hashes with real ones produced by your application code.
-- - For production: consider using a more robust PNR generator (e.g. prefix + random + checksum) and sign/encrypt any "remember me" cookies.
-- -----------------------------------------------------
