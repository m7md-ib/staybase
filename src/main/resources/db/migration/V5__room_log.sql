-- Who cleaned or repaired a room, and when. Entries are only ever added.
CREATE TABLE room_log (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  room_id     INT UNSIGNED NOT NULL,
  kind        ENUM('CLEANED','REPAIRED','OUT_OF_SERVICE','RETURNED') NOT NULL,
  note        VARCHAR(500) NULL,
  recorded_by BIGINT UNSIGNED NOT NULL,
  recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_room_log (room_id, id),
  CONSTRAINT fk_room_log_room FOREIGN KEY (room_id) REFERENCES room (id),
  CONSTRAINT fk_room_log_user FOREIGN KEY (recorded_by) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
