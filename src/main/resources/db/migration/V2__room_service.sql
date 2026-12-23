-- Room service: an order can be cancelled by reception, and sending the same form twice records it once.
ALTER TABLE service_request
  MODIFY status ENUM('RECEIVED','IN_PROGRESS','COMPLETED','CANCELLED') NOT NULL DEFAULT 'RECEIVED',
  ADD COLUMN request_key CHAR(36) NOT NULL AFTER reservation_id,
  ADD CONSTRAINT uq_request_key UNIQUE (request_key);

ALTER TABLE notification
  MODIFY request_status ENUM('RECEIVED','IN_PROGRESS','COMPLETED','CANCELLED') NOT NULL;
