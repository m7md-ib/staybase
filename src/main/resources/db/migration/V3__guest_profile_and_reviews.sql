-- Allergies are health data, so they are encrypted like ID numbers.
ALTER TABLE guest
  ADD COLUMN diet ENUM('VEGETARIAN','VEGAN') NULL AFTER nationality,
  ADD COLUMN allergies_cipher VARBINARY(1300) NULL AFTER diet,
  ADD COLUMN staff_note VARCHAR(1000) NULL AFTER allergies_cipher;

-- One review for each finished stay.
CREATE TABLE review (
  reservation_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  rating         TINYINT UNSIGNED NOT NULL,
  comment        VARCHAR(1000) NULL,
  created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_review_latest (created_at),
  CONSTRAINT fk_review_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
  CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
