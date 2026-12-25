# Build plan

Each milestone works end to end and is shown to the team before the next starts. Every one includes
tests, Arabic and English, and a short code walkthrough for the discussion.

| # | Milestone | Done when |
|---|---|---|
| M1 | Skeleton: project, database migration, base layout, two languages, build checks | App starts, applies the schema to MySQL, home page works in both languages |
| M2 | Accounts: register, log in, lock, reset, idle logout, roles, first manager, staff accounts | F1-F5 pass; each role is refused the others' pages |
| M3 | Rooms and prices: types, rooms, seasons, out of service, room board | F7, F8 pass; seasonal prices calculate correctly |
| M4 | Booking: search, book, guest records, lists, change, cancel, email | F6, F9-F15 pass; 50 simultaneous attempts on one room give one booking |
| M5 | Payment: fake gateway, holds, refunds, desk payments | F19, F20, F25 pass; repeated and late payment results are safe |
| M6 | Stay: check-in, check-out, invoice, cleaning | F16-F18 pass; check-out refused with a balance |
| M7 | Room service: item list, requests, status, notifications | F21-F23, F26 pass; charges appear on the invoice |
| M8 | Reports: bookings, occupancy, revenue | F24 passes; figures match hand-calculated sample data |
| M9 | Verify and hand over: security review, load test, browsers, backup restore, manual | Quality table in the PRD has a result for every row |

M4 comes before M5: desk bookings need no payment. Online booking opens in M5.

**Highest risks:** double booking (M4) and payment results (M5). Both get concurrency tests.

**If time runs short:** cut in this order: M8 to one page, desk refunds, seasonal rates. The last two
are SRS items, so cutting them needs team agreement.

**Team use:** each member can own one or two milestones and explain them in the discussion.

## Second release: the presentation (proposed 2026-12-25, waiting for approval)
The team asked for everything useful in the presentation. Same rules as above: each milestone works end to end, with
tests, both languages and the present design.

| # | Milestone | From slides | Done when |
|---|---|---|---|
| M10 | Guests: nationality, staff notes, food preferences and allergies, stay history, reviews after check-out | 3, 6, 9, 21 | Reception sees notes, preferences and past stays; a guest reviews only their own finished stay, once |
| M11 | Employees: job, birth date and age, monthly and annual salary, weekly shifts, tasks, evaluations | 3, 7, 20, 21 | Only the manager sees salaries and evaluations; employees see their own shifts and tasks; shifts of one person cannot overlap |
| M12 | Rooms: cleaning and maintenance log, "reserved" on the board, guest name on the room | 3, 8 | Every cleaning and repair shows who and when; a room with an arrival today shows as reserved |
| M13 | Food and facilities: kitchen page with allergies, QR code per dish, booking of gym, pool, spa and tours | 9, 10, 21, 23 | A slot never takes more people than its capacity, proven by a concurrency test; charges reach the invoice |
| M14 | Hand over: daily expenses per guest, wider reports, corrected ER diagram, manual, Windows package | 3, 11, 16-24 | All tests and the browser and accessibility checks pass again |

**Assumptions:** the kitchen page is opened by reception, without a new kind of account. Salaries are recorded, not paid out.
Allergies are optional health data, seen only by the guest and reception.

**Already covered:** guest details, room states, orders, cash and card payments, printed invoice, reports, and the
"digital interface" of slide 10, which is this website.

**Not copied:** errors in the slides' ER diagram (`docs/architecture/data-model.md`). One hotel stays: the slides describe
several rooms and employees in a hotel, not a screen for several hotels.

**Limit:** a phone can open a dish's QR code only when it can reach the site. The package runs on one computer only.
