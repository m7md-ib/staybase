# Data model

For a diagram to present and the list of tables, see [ER diagram and tables](er-diagram.md).

Source of truth: the files in `src/main/resources/db/migration`. Attributes below are abbreviated.

```mermaid
erDiagram
  APP_USER ||--o| GUEST : "has account"
  APP_USER ||--o| EMPLOYEE : "is staff"
  APP_USER ||--o{ PASSWORD_RESET_TOKEN : requests
  APP_USER ||--o{ RESERVATION : creates
  APP_USER ||--o{ NOTIFICATION : receives
  APP_USER |o--o{ PAYMENT : records
  APP_USER |o--o{ SERVICE_REQUEST : handles
  GUEST ||--o{ RESERVATION : books
  ROOM_TYPE ||--o{ ROOM : classifies
  ROOM_TYPE ||--o{ SEASONAL_RATE : "priced by"
  ROOM ||--o{ RESERVATION : "is booked in"
  ACTIVITY ||--o{ ACTIVITY_SESSION : "takes place in"
  ACTIVITY_SESSION ||--o{ ACTIVITY_BOOKING : "has places in"
  RESERVATION ||--o{ ACTIVITY_BOOKING : "takes part in"
  APP_USER ||--o{ ACTIVITY_BOOKING : enters
  ROOM ||--o{ ROOM_LOG : "cleaned or repaired"
  APP_USER ||--o{ ROOM_LOG : records
  RESERVATION ||--|{ RESERVATION_NIGHT : "consists of"
  RESERVATION ||--o| REVIEW : "rated by"
  RESERVATION ||--o{ PAYMENT : "paid by"
  PAYMENT |o--o{ PAYMENT : "refunded by"
  RESERVATION ||--o| INVOICE : "billed by"
  INVOICE ||--|{ INVOICE_LINE : contains
  RESERVATION ||--o{ SERVICE_REQUEST : "orders during stay"
  RESERVATION ||--o{ BOOKING_EMAIL : triggers
  SERVICE_REQUEST ||--|{ SERVICE_REQUEST_ITEM : contains
  SERVICE_ITEM ||--o{ SERVICE_REQUEST_ITEM : "ordered as"
  SERVICE_REQUEST ||--o{ NOTIFICATION : triggers
  EMPLOYEE ||--o{ WORK_SHIFT : works
  EMPLOYEE ||--o{ STAFF_TASK : "is given"
  EMPLOYEE ||--o{ EVALUATION : receives
  HOTEL { int id PK
    string name
    decimal tax_rate
    string currency }
  APP_USER { bigint id PK
    string email UK
    string phone UK
    enum role }
  GUEST { bigint id PK
    bigint user_id FK
    string full_name
    bytes id_number_cipher
    string nationality
    enum diet
    bytes allergies_cipher
    string staff_note }
  REVIEW { bigint reservation_id PK,FK
    int rating
    string comment }
  EMPLOYEE { bigint user_id PK,FK
    string first_name
    string last_name
    string job_title
    date birth_date
    decimal monthly_salary }
  WORK_SHIFT { bigint id PK
    bigint employee_id FK
    datetime starts_at
    datetime ends_at }
  STAFF_TASK { bigint id PK
    bigint employee_id FK
    string title
    date due_on
    datetime done_at }
  EVALUATION { bigint id PK
    bigint employee_id FK
    int rating }
  ROOM { int id PK
    string room_number UK
    int capacity
    decimal price_per_night
    enum status }
  ACTIVITY { int id PK
    enum kind
    string name_en
    string name_ar
    decimal price }
  ACTIVITY_SESSION { bigint id PK
    int activity_id FK
    datetime starts_at
    datetime ends_at
    int capacity
    boolean open }
  ACTIVITY_BOOKING { bigint id PK
    bigint session_id FK
    bigint reservation_id FK
    int people
    decimal unit_price
    enum status }
  ROOM_LOG { bigint id PK
    int room_id FK
    enum kind
    string note
    bigint recorded_by FK
    datetime recorded_at }
  RESERVATION { bigint id PK
    string booking_number UK
    bigint guest_id FK
    int room_id FK
    date check_in_date
    date check_out_date
    enum status }
  RESERVATION_NIGHT { bigint reservation_id PK,FK
    date stay_date PK
    int room_id FK
    decimal price
    int blocks_room }
  PAYMENT { bigint id PK
    enum kind
    enum method
    decimal amount }
  INVOICE { bigint id PK
    string invoice_number UK
    decimal total }
```

`HOTEL` is a single settings row, so nothing references it.

## Changes from the presentation ERD
| Presentation | Now | Why |
|---|---|---|
| One booking, many guests | One guest, many bookings | The diagram contradicted its own tables |
| Booking is a weak entity | Strong entity with its own key | It has a booking number |
| Three status columns on Room | One `status` | A room could be free and occupied at once |
| Booking to Payment 1:1 | 1:N | Refunds, desk payments, service charges |
| Food and Service, no junction tables | `service_item` + request + request item | Same behaviour; orders need quantity and price |
| Food_type as key, QR_code in Payment | Removed | One dish per type; unrelated column. The QR code of a dish is drawn from its id |
| Hotel_ID on Room and Employee | Removed | One hotel in this release |
| Age and yearly salary as attributes | Calculated from birth date and monthly salary | Stored copies go out of date |
| No accounts, invoice, seasons, ID number | Added | Required by the SRS |

## How double booking is prevented
Each booked night is a row in `reservation_night`, unique on room + night. If two people book the
same room together, MySQL accepts one and rejects the other. The check-out day has no row, so the
next guest can arrive that day.

## How a session never gets too many people
Booking places locks the session row, counts the places already taken, and only then adds the new ones. Bookings of the
same session therefore happen one after the other. A test sends ten bookings for three places at the same moment.

## Rules enforced by the application
Room capacity, non-overlapping seasons, the 24-hour limit, valid status changes, unpaid balance at
check-out, refunds not above the original charge, and service requests only while checked in.

## Lifecycle
Bookings, payments and invoices are never deleted; status changes instead. Changing dates replaces
the night rows in one transaction. How long ID numbers are kept must follow local law: undecided.

`V2__room_service.sql` adds the `CANCELLED` status to orders and notifications, and a unique `request_key` on orders so
that sending the same form twice records it once.

`V3__guest_profile_and_reviews.sql` adds the food preference, allergies and staff note to guests, and the `review` table.
Allergies are health data, so they are encrypted like ID numbers. The booking is the key of a review: one per stay.

`V4__employee_records.sql` adds job, birth date and salary to employees, and the tables for shifts, tasks and evaluations.
Shift times are in hotel time. Planning locks the employee's row, so two forms sent together cannot overlap.

`V5__room_log.sql` adds the log of cleaning, repairs and outages of each room.

`V6__menu_and_activities.sql` adds descriptions of dishes, the three activity tables, and activity lines on invoices.
