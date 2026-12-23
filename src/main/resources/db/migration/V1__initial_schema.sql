-- StayBase initial schema. Target: MySQL 8.4, InnoDB.
-- Money: DECIMAL(10,3), before tax unless named otherwise. DATETIME values are UTC.

-- One row: this release serves a single hotel.
CREATE TABLE hotel (
  id             TINYINT UNSIGNED NOT NULL PRIMARY KEY,
  name           VARCHAR(120) NOT NULL,
  location       VARCHAR(255) NOT NULL,
  stars          TINYINT UNSIGNED NOT NULL,
  email          VARCHAR(254) NOT NULL,
  phone          VARCHAR(20)  NOT NULL,
  currency       CHAR(3)      NOT NULL,
  tax_rate       DECIMAL(5,4) NOT NULL,
  time_zone      VARCHAR(50)  NOT NULL,
  check_in_time  TIME NOT NULL DEFAULT '14:00:00',
  check_out_time TIME NOT NULL DEFAULT '12:00:00',
  CONSTRAINT ck_hotel_single CHECK (id = 1),
  CONSTRAINT ck_hotel_stars CHECK (stars BETWEEN 1 AND 5),
  CONSTRAINT ck_hotel_tax CHECK (tax_rate >= 0 AND tax_rate < 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE app_user (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  email              VARCHAR(254) NOT NULL,
  phone              VARCHAR(20)  NOT NULL,
  password_hash      VARCHAR(255) NOT NULL,
  role               ENUM('GUEST','RECEPTIONIST','MANAGER') NOT NULL,
  language           ENUM('ar','en') NOT NULL DEFAULT 'ar',
  enabled            BOOLEAN NOT NULL DEFAULT TRUE,
  failed_login_count TINYINT UNSIGNED NOT NULL DEFAULT 0,
  locked_until       DATETIME(6) NULL,
  created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_user_email (email),
  UNIQUE KEY uq_user_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE password_reset_token (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT UNSIGNED NOT NULL,
  token_hash BINARY(32)  NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  used_at    DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_reset_token (token_hash),
  KEY ix_reset_user (user_id),
  CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE employee (
  user_id    BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  first_name VARCHAR(60) NOT NULL,
  last_name  VARCHAR(60) NOT NULL,
  hired_on   DATE NOT NULL,
  CONSTRAINT fk_employee_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- user_id is NULL when reception created the guest and there is no online account.
CREATE TABLE guest (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id          BIGINT UNSIGNED NULL,
  full_name        VARCHAR(120) NOT NULL,
  email            VARCHAR(254) NOT NULL,
  phone            VARCHAR(20)  NOT NULL,
  nationality      CHAR(2) NULL,
  id_type          ENUM('NATIONAL_ID','PASSPORT') NULL,
  id_number_cipher VARBINARY(255) NULL,
  created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_guest_user (user_id),
  KEY ix_guest_name (full_name),
  KEY ix_guest_phone (phone),
  CONSTRAINT fk_guest_user FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT ck_guest_id CHECK ((id_type IS NULL) = (id_number_cipher IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE room_type (
  id      SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name_en VARCHAR(60) NOT NULL,
  name_ar VARCHAR(60) NOT NULL,
  UNIQUE KEY uq_room_type_en (name_en),
  UNIQUE KEY uq_room_type_ar (name_ar)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE room (
  id              INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  room_number     VARCHAR(10) NOT NULL,
  room_type_id    SMALLINT UNSIGNED NOT NULL,
  floor           SMALLINT NOT NULL,
  capacity        TINYINT UNSIGNED NOT NULL,
  price_per_night DECIMAL(10,3) NOT NULL,
  status          ENUM('AVAILABLE','OCCUPIED','NEEDS_CLEANING','OUT_OF_SERVICE') NOT NULL DEFAULT 'AVAILABLE',
  created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_room_number (room_number),
  KEY ix_room_type (room_type_id),
  CONSTRAINT fk_room_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
  CONSTRAINT ck_room_capacity CHECK (capacity > 0),
  CONSTRAINT ck_room_price CHECK (price_per_night >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- multiplier 1.2000 = 20% above the normal price. The service rejects overlapping seasons.
CREATE TABLE seasonal_rate (
  id           INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  room_type_id SMALLINT UNSIGNED NOT NULL,
  name         VARCHAR(80) NOT NULL,
  first_night  DATE NOT NULL,
  last_night   DATE NOT NULL,
  multiplier   DECIMAL(5,4) NOT NULL,
  KEY ix_season_lookup (room_type_id, first_night, last_night),
  CONSTRAINT fk_season_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
  CONSTRAINT ck_season_dates CHECK (last_night >= first_night),
  CONSTRAINT ck_season_multiplier CHECK (multiplier > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE reservation (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  booking_number     CHAR(10) NOT NULL,
  guest_id           BIGINT UNSIGNED NOT NULL,
  room_id            INT UNSIGNED NOT NULL,
  created_by_user_id BIGINT UNSIGNED NOT NULL,
  check_in_date      DATE NOT NULL,
  check_out_date     DATE NOT NULL,
  guest_count        TINYINT UNSIGNED NOT NULL,
  status             ENUM('PENDING_PAYMENT','CONFIRMED','CHECKED_IN','CHECKED_OUT','CANCELLED','EXPIRED','NO_SHOW') NOT NULL,
  tax_rate           DECIMAL(5,4) NOT NULL,
  hold_expires_at    DATETIME(6) NULL,
  checked_in_at      DATETIME(6) NULL,
  checked_out_at     DATETIME(6) NULL,
  cancelled_at       DATETIME(6) NULL,
  version            INT UNSIGNED NOT NULL DEFAULT 0,
  created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_booking_number (booking_number),
  UNIQUE KEY uq_reservation_room (id, room_id),
  KEY ix_reservation_guest (guest_id),
  KEY ix_reservation_room (room_id),
  KEY ix_reservation_creator (created_by_user_id),
  KEY ix_reservation_status_date (status, check_in_date),
  CONSTRAINT fk_reservation_guest FOREIGN KEY (guest_id) REFERENCES guest (id),
  CONSTRAINT fk_reservation_room FOREIGN KEY (room_id) REFERENCES room (id),
  CONSTRAINT fk_reservation_creator FOREIGN KEY (created_by_user_id) REFERENCES app_user (id),
  CONSTRAINT ck_reservation_dates CHECK (check_out_date > check_in_date),
  CONSTRAINT ck_reservation_guests CHECK (guest_count > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- One row per booked night. uq_room_night makes double booking impossible.
-- blocks_room is 1 while the booking holds the room and NULL once it is cancelled, expired
-- or a no-show. UNIQUE ignores NULLs, so the night is free again and its price is kept.
CREATE TABLE reservation_night (
  reservation_id BIGINT UNSIGNED NOT NULL,
  stay_date      DATE NOT NULL,
  room_id        INT UNSIGNED NOT NULL,
  price          DECIMAL(10,3) NOT NULL,
  blocks_room    TINYINT NULL DEFAULT 1,
  PRIMARY KEY (reservation_id, stay_date),
  UNIQUE KEY uq_room_night (room_id, stay_date, blocks_room),
  KEY ix_night_reservation_room (reservation_id, room_id),
  CONSTRAINT fk_night_reservation FOREIGN KEY (reservation_id, room_id) REFERENCES reservation (id, room_id),
  CONSTRAINT ck_night_blocks CHECK (blocks_room = 1),
  CONSTRAINT ck_night_price CHECK (price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Never add a card number or CVV column here. amount includes tax.
CREATE TABLE payment (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  reservation_id      BIGINT UNSIGNED NOT NULL,
  kind                ENUM('CHARGE','REFUND') NOT NULL,
  method              ENUM('CARD_ONLINE','CARD_DESK','CASH') NOT NULL,
  status              ENUM('PENDING','SUCCEEDED','FAILED') NOT NULL,
  amount              DECIMAL(10,3) NOT NULL,
  refunds_payment_id  BIGINT UNSIGNED NULL,
  provider_reference  VARCHAR(120) NULL,
  card_last4          CHAR(4) NULL,
  idempotency_key     CHAR(36) NOT NULL,
  recorded_by_user_id BIGINT UNSIGNED NULL,
  created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_payment_idempotency (idempotency_key),
  UNIQUE KEY uq_payment_provider (provider_reference),
  KEY ix_payment_reservation (reservation_id),
  KEY ix_payment_refunds (refunds_payment_id),
  KEY ix_payment_recorder (recorded_by_user_id),
  KEY ix_payment_report (status, created_at),
  CONSTRAINT fk_payment_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
  CONSTRAINT fk_payment_refunds FOREIGN KEY (refunds_payment_id) REFERENCES payment (id),
  CONSTRAINT fk_payment_recorder FOREIGN KEY (recorded_by_user_id) REFERENCES app_user (id),
  CONSTRAINT ck_payment_amount CHECK (amount > 0),
  CONSTRAINT ck_payment_refund CHECK ((kind = 'REFUND') = (refunds_payment_id IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Snapshot issued at check-out: later price changes must not alter it.
CREATE TABLE invoice (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  reservation_id BIGINT UNSIGNED NOT NULL,
  invoice_number VARCHAR(20) NOT NULL,
  subtotal       DECIMAL(10,3) NOT NULL,
  tax            DECIMAL(10,3) NOT NULL,
  total          DECIMAL(10,3) NOT NULL,
  issued_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  UNIQUE KEY uq_invoice_reservation (reservation_id),
  UNIQUE KEY uq_invoice_number (invoice_number),
  CONSTRAINT fk_invoice_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
  CONSTRAINT ck_invoice_total CHECK (total = subtotal + tax)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE invoice_line (
  invoice_id  BIGINT UNSIGNED NOT NULL,
  line_no     SMALLINT UNSIGNED NOT NULL,
  kind        ENUM('ROOM','SERVICE') NOT NULL,
  description VARCHAR(200) NOT NULL,
  quantity    SMALLINT UNSIGNED NOT NULL,
  unit_price  DECIMAL(10,3) NOT NULL,
  PRIMARY KEY (invoice_id, line_no),
  CONSTRAINT fk_line_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
  CONSTRAINT ck_line_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Replaces the separate Food and Service entities: both are priced items a guest orders.
CREATE TABLE service_item (
  id          INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  category    ENUM('FOOD','CLEANING','LAUNDRY','EXTRA') NOT NULL,
  name_en     VARCHAR(100) NOT NULL,
  name_ar     VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  price       DECIMAL(10,3) NOT NULL,
  active      BOOLEAN NOT NULL DEFAULT TRUE,
  KEY ix_item_category (category, active),
  CONSTRAINT ck_item_price CHECK (price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE service_request (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  reservation_id     BIGINT UNSIGNED NOT NULL,
  status             ENUM('RECEIVED','IN_PROGRESS','COMPLETED') NOT NULL DEFAULT 'RECEIVED',
  note               VARCHAR(500) NULL,
  handled_by_user_id BIGINT UNSIGNED NULL,
  created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  KEY ix_request_reservation (reservation_id),
  KEY ix_request_handler (handled_by_user_id),
  KEY ix_request_queue (status, created_at),
  CONSTRAINT fk_request_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
  CONSTRAINT fk_request_handler FOREIGN KEY (handled_by_user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE service_request_item (
  service_request_id BIGINT UNSIGNED NOT NULL,
  service_item_id    INT UNSIGNED NOT NULL,
  quantity           TINYINT UNSIGNED NOT NULL,
  unit_price         DECIMAL(10,3) NOT NULL,
  PRIMARY KEY (service_request_id, service_item_id),
  KEY ix_request_item_item (service_item_id),
  CONSTRAINT fk_request_item_request FOREIGN KEY (service_request_id) REFERENCES service_request (id),
  CONSTRAINT fk_request_item_item FOREIGN KEY (service_item_id) REFERENCES service_item (id),
  CONSTRAINT ck_request_item_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notification (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id            BIGINT UNSIGNED NOT NULL,
  service_request_id BIGINT UNSIGNED NOT NULL,
  request_status     ENUM('RECEIVED','IN_PROGRESS','COMPLETED') NOT NULL,
  read_at            DATETIME(6) NULL,
  created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_notification_user (user_id, read_at, created_at),
  KEY ix_notification_request (service_request_id),
  CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_notification_request FOREIGN KEY (service_request_id) REFERENCES service_request (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Written in the same transaction as the booking, so a mail outage cannot lose the message.
CREATE TABLE booking_email (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  reservation_id  BIGINT UNSIGNED NOT NULL,
  kind            ENUM('CONFIRMED','CHANGED','CANCELLED') NOT NULL,
  status          ENUM('PENDING','SENT','FAILED') NOT NULL DEFAULT 'PENDING',
  attempts        TINYINT UNSIGNED NOT NULL DEFAULT 0,
  next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  sent_at         DATETIME(6) NULL,
  created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_email_queue (status, next_attempt_at),
  KEY ix_email_reservation (reservation_id),
  CONSTRAINT fk_email_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
