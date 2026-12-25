-- A dish can be described on its own page, which its QR code opens.
ALTER TABLE service_item
  RENAME COLUMN description TO description_en,
  ADD COLUMN description_ar VARCHAR(500) NULL AFTER name_ar;

-- Gym, pool, spa and tours. Guests book places in a session.
CREATE TABLE activity (
  id             INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  kind           ENUM('GYM','POOL','SPA','TOUR') NOT NULL,
  name_en        VARCHAR(80) NOT NULL,
  name_ar        VARCHAR(80) NOT NULL,
  description_en VARCHAR(500) NULL,
  description_ar VARCHAR(500) NULL,
  price          DECIMAL(10,3) NOT NULL,
  active         BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT ck_activity_price CHECK (price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Times are hotel time, like work shifts.
CREATE TABLE activity_session (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  activity_id INT UNSIGNED NOT NULL,
  starts_at   DATETIME NOT NULL,
  ends_at     DATETIME NOT NULL,
  capacity    SMALLINT UNSIGNED NOT NULL,
  open        BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uq_session_start (activity_id, starts_at),
  KEY ix_session_start (starts_at),
  CONSTRAINT fk_session_activity FOREIGN KEY (activity_id) REFERENCES activity (id),
  CONSTRAINT ck_session_times CHECK (ends_at > starts_at),
  CONSTRAINT ck_session_capacity CHECK (capacity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- The price per person is the one of the moment of booking.
CREATE TABLE activity_booking (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  session_id     BIGINT UNSIGNED NOT NULL,
  reservation_id BIGINT UNSIGNED NOT NULL,
  booking_key    CHAR(36) NOT NULL,
  people         TINYINT UNSIGNED NOT NULL,
  unit_price     DECIMAL(10,3) NOT NULL,
  status         ENUM('BOOKED','CANCELLED') NOT NULL DEFAULT 'BOOKED',
  created_by     BIGINT UNSIGNED NOT NULL,
  created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  cancelled_at   DATETIME(6) NULL,
  UNIQUE KEY uq_activity_booking_key (booking_key),
  KEY ix_activity_booking_session (session_id, status),
  KEY ix_activity_booking_reservation (reservation_id),
  KEY ix_activity_booking_creator (created_by),
  CONSTRAINT fk_activity_booking_session FOREIGN KEY (session_id) REFERENCES activity_session (id),
  CONSTRAINT fk_activity_booking_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
  CONSTRAINT fk_activity_booking_creator FOREIGN KEY (created_by) REFERENCES app_user (id),
  CONSTRAINT ck_activity_booking_people CHECK (people > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE invoice_line MODIFY kind ENUM('ROOM','SERVICE','ACTIVITY') NOT NULL;
