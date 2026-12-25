-- Age and yearly salary are calculated, never stored.
ALTER TABLE employee
  ADD COLUMN job_title VARCHAR(80) NULL AFTER last_name,
  ADD COLUMN birth_date DATE NULL AFTER job_title,
  ADD COLUMN monthly_salary DECIMAL(10,3) NULL AFTER hired_on,
  ADD CONSTRAINT ck_employee_salary CHECK (monthly_salary >= 0);

-- In hotel time. A night shift ends on the next day.
CREATE TABLE work_shift (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  employee_id BIGINT UNSIGNED NOT NULL,
  starts_at   DATETIME NOT NULL,
  ends_at     DATETIME NOT NULL,
  UNIQUE KEY uq_shift_start (employee_id, starts_at),
  KEY ix_shift_time (starts_at),
  CONSTRAINT fk_shift_employee FOREIGN KEY (employee_id) REFERENCES employee (user_id),
  CONSTRAINT ck_shift_time CHECK (ends_at > starts_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE staff_task (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  employee_id BIGINT UNSIGNED NOT NULL,
  title       VARCHAR(200) NOT NULL,
  due_on      DATE NULL,
  done_at     DATETIME(6) NULL,
  CONSTRAINT fk_task_employee FOREIGN KEY (employee_id) REFERENCES employee (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE evaluation (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  employee_id  BIGINT UNSIGNED NOT NULL,
  evaluated_on DATE NOT NULL,
  rating       TINYINT UNSIGNED NOT NULL,
  comment      VARCHAR(1000) NULL,
  CONSTRAINT fk_evaluation_employee FOREIGN KEY (employee_id) REFERENCES employee (user_id),
  CONSTRAINT ck_evaluation_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
