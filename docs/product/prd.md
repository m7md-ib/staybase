# StayBase: Product Requirements

Status: approved 2026-12-22 (gate G1). Sources: "system requirement" document (SRS) and
the StayBase presentation. Where they differ, the SRS wins unless stated here.
Items marked **[A]** are assumptions that the team should confirm.

## 1. Summary
StayBase is a web system for one hotel. Guests search, book, pay and request room service.
Reception runs bookings, arrivals and departures. The manager controls rooms and prices and
reads reports. It replaces manual booking, which causes conflicts and unclear availability.

**Success:** no double bookings; a new guest books in under 5 minutes; one full stay
(book, check in, request service, invoice, check out) runs end to end with no manual fix.

## 2. Roles
| Role | Main jobs |
|---|---|
| Guest | Own account, own bookings, payment, room service during own stay |
| Receptionist | Guests, all bookings, check-in/out, desk payments, service requests, confirm cleaning **[A]** |
| Manager | Rooms, seasonal rates, reports, view all bookings, create receptionist accounts **[A]** |

The first manager account is created at installation. Staff cannot self-register **[A]**.
Staff choose their own password through an emailed link valid for 24 hours, and the manager can switch
a receptionist's account off **[A]**.

## 3. Functional requirements (first release)
### Accounts
- F1 Guest registers with name, email, phone and password. Email and phone are unique.
- F2 Log in with email or phone, plus password.
- F3 Reset a forgotten password by emailed link. It is single-use and expires in 30 minutes **[A]**.
- F4 Lock the account for 15 minutes after 5 consecutive failed logins.
- F5 Log out.

### Guests and rooms
- F6 Receptionist adds and updates guests (name, ID/passport number, phone, email).
- F7 Manager adds and updates rooms (number, type, capacity, price per night, status).
  Occupied and Needs Cleaning are set by check-in and check-out, not by hand **[A]**.
- F8 Manager marks a room Out of Service; it disappears from search.

### Reservations
- F9 Guest or receptionist searches by check-in, check-out and number of guests.
- F10 Guest or receptionist books an available room.
- F11 Confirmation email with a unique booking number within 1 minute of confirmation.
- F12 Change dates or room type up to 24 hours before check-in, if available. The price is
  recalculated; the difference is refunded, or paid online or at the desk before check-out **[A]**.
- F13 Cancel up to 24 hours before check-in.
- F14 Receptionist and manager list all reservations, filtered by date, guest name and status.
- F15 Guest sees only their own reservations.

### Stay
- F16 Receptionist checks in a confirmed reservation.
- F17 Receptionist checks a guest out.
- F18 Check-out invoice lists room charges, room service charges and taxes.

### Payment
- F19 Guest pays online by credit card.
- F20 A cancellation within the allowed period refunds the original card.
- F25 Receptionist records cash or card payments at the desk (from the presentation).

### Room service
- F21 Guest requests food, cleaning, laundry or extra items, only while checked in.
- F22 Receptionist views requests and sets Received, In Progress or Completed.
- F23 Guest gets an in-app notification on each status change.
- F26 Manager maintains the food and service list with prices (from the presentation).

### Reports
- F24 Manager views daily bookings, occupancy rate and revenue.

### Second release, from the presentation
Built milestone by milestone, see `docs/plan.md`.
- F27 Guest can give nationality, food preference (vegetarian or vegan) and allergies. All optional.
- F28 Receptionist sees them on the booking, at check-in and on food orders, and keeps a note the guest never sees.
- F29 Receptionist sees a guest's past and coming bookings, finished stays and nights.
- F30 Guest rates a finished stay from 1 to 5 with an optional comment, once. Manager reads all reviews.
- F31 Manager keeps job, birth date, hiring date and monthly salary of employees. Age and yearly salary are calculated;
  salaries are recorded, not paid.
- F32 Manager plans weekly shifts, also overnight. Shifts of one person never overlap.
- F33 Manager gives tasks with an optional last day. Employees see their own shifts and tasks and mark tasks as done.
- F34 Manager records evaluations from 1 to 5. Employees see neither evaluations nor salaries.

## 4. Business rules
- D1 No double booking of a room for overlapping dates. Enforced in the database transaction,
  not only on screen. One stay may start the day another ends.
- D2 Price per night includes taxes and seasonal rates.
  The manager enters the price before tax. A season changes the price of one room type by a percentage;
  seasons of a type cannot overlap **[A]**. The longest stay is 90 nights **[A]**.
- D3 Check-in 2:00 PM, check-out 12:00 PM.
  On the check-in day reception may let the guest in earlier if the room is ready, and later until the last
  booked night is over **[A]**.
- D4 ID or passport number is required at check-in.
- D5 Guests cannot exceed room capacity.
- D6 Check-out date must be after check-in date.
- D7 No check-out while the invoice has an unpaid balance.
- D8 After check-out the room is Needs Cleaning, and Available only once cleaning is confirmed.
- D9 **[A]** Online booking: the room price is paid when booking. An unpaid booking holds the
  room for 15 minutes, then expires. A guest can have at most 3 unpaid bookings. Room service is paid by
  check-out.
- D10 **[A]** Desk booking: confirmed immediately; can be paid later, before check-out.
- D11 **[A]** The 24-hour limit counts back from 2:00 PM on the check-in date. Later
  cancellations and no-shows get no refund.
- D12 **[A]** Desk payments are refunded at the desk and recorded.
- D13 **[A]** Room status describes the room now. Future availability comes from reservations,
  so a room that needs cleaning can still be booked for next week, but not checked into.
- D14 **[A]** If the booked room is not ready, reception can choose another ready room at check-in. The booked
  price stays.
- D15 **[A]** A guest who leaves early pays all booked nights; the unused nights become free for others.
- D16 **[A]** From the day after the check-in date, reception can record a no-show, which frees the room.
- D17 **[A]** Room service prices are before tax, like room prices, and an order keeps the price of the moment it was
  sent. Reception can order for a guest who calls, and can cancel an order that is not completed; cancelled orders
  are not charged. Check-out waits until every order is completed or cancelled.
- D18 **[A]** Reports count by hotel day. New bookings: made that day, without cancelled and unpaid ones. Occupancy: rooms
  booked for the night out of all rooms the hotel had, also those out of service. Revenue: money received less money
  given back, tax included. A report covers at most 92 days.
- D19 **[A]** The manager edits the hotel details. The currency is fixed after the first booking, and a new tax rate is for
  new bookings only.
- D20 **[A]** "Reserved" on the board is worked out, not stored: the room is available and its guest arrives today, or is
  late with booked nights left. The room log keeps who cleaned or repaired a room and when; entries are never changed.
  Taking a room out of service needs a reason, and a recorded repair needs a note.
- D21 **[A]** Gym, pool, spa and tours are booked during the stay, by the guest or by reception, for sessions before the
  check-out time and for at most as many people as the booking has. The price is per person, before tax, and is added to
  the bill at once. Guests cancel up to 2 hours before the start, reception until the start; later the place is charged.
  Check-out waits until activities still to come are cancelled.
- D22 **[A]** Food and other services sent in one form become two orders, because the kitchen finishes one and reception
  the other. The kitchen page shows allergies and diet, but no names. A dish's QR code opens its public page; ordering
  needs a login.
- D23 **[A]** Expenses by day show the bill of a stay sorted by day, before tax; its total is that of the invoice. An order
  counts on the day it was sent, an activity on the day it takes place. In reports, sales are what guests are charged for
  the period, before tax, without cancelled bookings; revenue stays the money received, with tax.

Reservation states: Pending Payment, Confirmed, Checked In, Checked Out, Cancelled, Expired,
No Show. Room states: Available, Occupied, Needs Cleaning, Out of Service. The board also shows
Reserved (D20).

## 5. Quality requirements
| ID | Requirement | How we will show it |
|---|---|---|
| N1 | 95% of requests within 3 s | Load test |
| N2 | 500 concurrent users within 3 s | Load test; result depends on the machine |
| N3 | 99.9% availability | Design goal only; cannot be proven without long-term hosting |
| N4 | 99% of booking transactions succeed | Automated concurrent-booking tests |
| N5 | Daily backup, restore within 4 hours | Backup script and a timed restore |
| N6 | New guest books within 5 minutes | Trial with people who have not seen it |
| N7 | Arabic (RTL) and English | Review of every screen in both |
| N8 | Latest two Chrome, Safari, Firefox; Android and iOS browsers | Browser checks; real iPhone needed for iOS |
| N9 | Authentication required, passwords hashed | Automated tests, review |
| N10 | Access by role, enforced on the server | Tests for each role |
| N11 | Automatic logout after 15 minutes idle | Automated test |
| N12 | User manual, within 4 months | Deliverable |
| N13 | Java and MySQL | Fixed constraint |
| N14 | Coding standards | Formatter and checks in the build |
| N15 | Bank payment gateway | Provider test mode behind a replaceable interface |
| N16 | Local data protection law | Checklist; not legal advice |
| N17 | PCI DSS | Card data goes to the provider only; no certification claimed |
| N18 | Personal and payment data encrypted, not shared | ID numbers and allergies encrypted; HTTPS when hosted |
| N19 | No marketing use without consent | No marketing features in this release |
| N20 | Show only the last 4 card digits | Only the last 4 are ever stored |
| N21 | Never keep the CVV | It never reaches our server |

## 6. Later, not in the first release
All but several hotels are now planned for the second release (`docs/plan.md`).

| Item (from the presentation) | Reason |
|---|---|
| Salaries, schedules, evaluations | A separate HR system; absent from the SRS. Added in M11 |
| Gym, pool, spa, tours | Needs its own scheduling; absent from the SRS. Added in M13 |
| Reviews and guest preferences | Useful, but not needed for a full stay. Added in M10 |
| Several hotels | Affects every table and permission; the SRS describes one |
| Cleaning and maintenance log, reserved rooms | From slide 8; absent from the SRS. Added in M12 |
| Food QR codes | Purpose not explained in either file. Added in M13: a code opens the page of its dish |

Not planned: native mobile apps, real card charges, booking-site integrations.

## 7. Risks
| Risk | Response |
|---|---|
| Two people book the last room together | Database locking, proven by a test |
| Payment succeeds but the booking fails | Idempotent payment handling and automatic refund |
| Scope grows back to everything in the slides | Changes to section 6 need team agreement |
| Team cannot explain the code in the discussion | Simple structure; walkthrough per milestone |

## 8. Open questions
1. Submission date?
2. Has the instructor required a specific Java technology (web, JavaFX, no frameworks)?
3. Is anything in section 6 required for grading?
4. Currency and tax rate? Both will be settings, so this does not block design.
