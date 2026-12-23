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
