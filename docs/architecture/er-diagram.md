# ER diagram and tables

![Corrected ER diagram](er-diagram.png)

For the presentation use [er-diagram.png](er-diagram.png), or [er-diagram.svg](er-diagram.svg), which stays sharp at any
size. The [data model](data-model.md) lists what was wrong in the first diagram and has a diagram of every table.

## Tables
All 26 tables of the database. **Bold** is the primary key, an arrow points to the table a foreign key refers to.

| Table | Columns |
|---|---|
| `activity` | **id**, kind, name_en, name_ar, description_en, description_ar, price, active |
| `activity_booking` | **id**, session_id → activity_session, reservation_id → reservation, booking_key, people, unit_price, status, created_by → app_user, created_at, cancelled_at |
| `activity_session` | **id**, activity_id → activity, starts_at, ends_at, capacity, open |
| `app_user` | **id**, email, phone, password_hash, role, language, enabled, failed_login_count, locked_until, created_at, updated_at |
| `booking_email` | **id**, reservation_id → reservation, kind, status, attempts, next_attempt_at, sent_at, created_at |
| `employee` | **user_id** → app_user, first_name, last_name, job_title, birth_date, hired_on, monthly_salary |
| `evaluation` | **id**, employee_id → employee, evaluated_on, rating, comment |
| `guest` | **id**, user_id → app_user, full_name, email, phone, nationality, diet, allergies_cipher, staff_note, id_type, id_number_cipher, created_at, updated_at |
| `hotel` | **id**, name, location, stars, email, phone, currency, tax_rate, time_zone, check_in_time, check_out_time |
| `invoice` | **id**, reservation_id → reservation, invoice_number, subtotal, tax, total, issued_at |
| `invoice_line` | **invoice_id** → invoice, **line_no**, kind, description, quantity, unit_price |
| `notification` | **id**, user_id → app_user, service_request_id → service_request, request_status, read_at, created_at |
| `password_reset_token` | **id**, user_id → app_user, token_hash, expires_at, used_at, created_at |
| `payment` | **id**, reservation_id → reservation, kind, method, status, amount, refunds_payment_id → payment, provider_reference, card_last4, idempotency_key, recorded_by_user_id → app_user, created_at, updated_at |
| `reservation` | **id**, booking_number, guest_id → guest, room_id → room, created_by_user_id → app_user, check_in_date, check_out_date, guest_count, status, tax_rate, hold_expires_at, checked_in_at, checked_out_at, cancelled_at, version, created_at, updated_at |
| `reservation_night` | **reservation_id** → reservation, **stay_date**, room_id → reservation (with reservation_id), price, blocks_room |
| `review` | **reservation_id** → reservation, rating, comment, created_at |
| `room` | **id**, room_number, room_type_id → room_type, floor, capacity, price_per_night, status, created_at, updated_at |
| `room_log` | **id**, room_id → room, kind, note, recorded_by → app_user, recorded_at |
| `room_type` | **id**, name_en, name_ar |
| `seasonal_rate` | **id**, room_type_id → room_type, name, first_night, last_night, multiplier |
| `service_item` | **id**, category, name_en, name_ar, description_ar, description_en, price, active |
| `service_request` | **id**, reservation_id → reservation, request_key, status, note, handled_by_user_id → app_user, created_at, updated_at |
| `service_request_item` | **service_request_id** → service_request, **service_item_id** → service_item, quantity, unit_price |
| `staff_task` | **id**, employee_id → employee, title, due_on, done_at |
| `work_shift` | **id**, employee_id → employee, starts_at, ends_at |

## Normal forms
- **First:** every column holds one value. Order lines, invoice lines and nights are rows, not lists.
- **Second:** in tables with a key of two columns, such as `service_request_item`, the other columns depend on both.
- **Third:** columns depend only on the key. Room type names are in `room_type`, not repeated on each room.

These copies are kept on purpose:
- `reservation_night.price`, `service_request_item.unit_price`, `activity_booking.unit_price` and `reservation.tax_rate` are
  the values of the moment of booking. A new price must not change an old bill.
- `invoice` and `invoice_line` store the printed invoice as it was issued.
- `reservation_night.room_id` repeats the room of the booking, because the database can then refuse a double booking by
  itself. Its foreign key covers booking and room together, so the two can never differ.
