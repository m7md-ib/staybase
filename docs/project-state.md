# Project State

> Single source of truth for progress across sessions. Read first, update at every change.

- **Project:** StayBase: web system for running one hotel (bookings, stays, payment, room service)
- **Current stage:** 4 Build, second release (M10-M14). The first release, M1-M9, is approved
- **Next step:** The user reviews M14 (expenses by day, wider reports, ER diagram, manual, Windows package; branch `feat/m14-hand-over`). It is the last milestone. From the first release only the untested rows in `docs/quality/results.md` remain: Firefox, Safari, phones, a trial with new users
- **Waiting on user:** Windows permission prompt for the permanent JDK/MySQL install; submission date and required Java technology

## Gates
| Gate | Status | Date | Notes |
|---|---|---|---|
| G1 Discover (PRD, scope) | approved | 2026-12-22 | docs/product/prd.md |
| G2 Design | approved | 2026-12-22 | Direction A |
| G3 Plan | approved | 2026-12-23 | |
| G4 Build milestones | approved | | M1: approved 2026-12-23; M2: approved 2026-12-23; M3: approved 2026-12-23; M4: approved 2026-12-23; M5: approved 2026-12-23; M6: approved 2026-12-23; M7: approved 2026-12-23; M8: approved 2026-12-24; M9: approved 2026-12-24 |
| G3 Plan, second release | approved | 2026-12-25 | M10: approved 2026-12-25; M11: approved 2026-12-25; M12: approved 2026-12-25; M13: approved 2026-12-25; M14: built and tested, waiting for approval |
- Lobby redesign (CSS and templates only): approved 2026-12-24, see docs/design/system.md
| G5 Verify | approved | 2026-12-24 | docs/quality/results.md, docs/security/review.md |
| G6 Production deploy approval | pending | | |

## Key decisions
- 2026-12-22: Deliverable is a full working system, not documentation only (user)
- Fixed by SRS: Java and MySQL
- Approved 2026-12-22: Spring Boot + Thymeleaf (ADR 0001), night rows against double booking (ADR 0002)
- 2026-12-23: The project is a university demo and is shown to the instructor through a public GitHub repository, without hosting (user)
- 2026-12-23: All nine milestones stay; a reduced scope was offered and declined (user)

- 2026-12-25: The presentation's features are added as a second release; payment and email stay simulated (user)
- 2026-12-25: Allergies and the staff note are hidden from the manager. A review cannot be changed after sending

- 2026-12-25: The week of the shift plan starts on Sunday

- 2026-12-25: ZXing core 3.5.4 (Apache 2.0) draws the QR codes; 3.6.0 was only days old

## Open issues and risks
- Dish QR codes contain `STAYBASE_BASE_URL`. With the default address they open only on the same computer
- Closing a session keeps its bookings; reception cancels them and tells the guests. There is no automatic message
- Every employee has a reception or manager account. Cleaners or cooks could only be added as reception, which would open
  bookings and guest data to them. A separate kind of account needs the user's decision
- V1 schema verified on MySQL 8.4.9 (2026-12-23). Slide ERD errors it corrects:
  Guest-Booking cardinality reversed; Booking drawn as weak
  entity; room status split into 3 columns; Payment 1:1; no junction tables for food/services;
  Food_type as primary key; QR_code in Payment; no roles, invoice, seasonal rates or ID number
- A room can go out of service with upcoming bookings: the manager gets their number and reception sees a
  warning on each booking. A capacity below that of an upcoming booking is refused
- A change that raises the price applies at once; the guest pays the difference online or at the desk before
  check-out. So a guest can add nights without paying for them first
- A real payment provider needs its host in the `form-action` content policy
- Front-end review by another tool applied 2026-12-23 (search on the home page, room cards, hover, current page, language
  switch). Left out: a description per room type, which needs a new column and form fields
- The external front-end review prompt is in `frontend-review/` (local only, not committed)
- Extending a stay after check-in is not possible yet: reception makes a new booking for the extra nights. An
  overdue guest is shown on the reception page, and the extra nights are not charged automatically
- Alerts are polled every 15 s. `IdleSessionFilter` keeps this from extending a session: only pages a person opens do
- Reports: a later cancellation lowers the bookings of the day it was made, and past out-of-service days are not recorded.
  An online payment counts on the day it was started, as shown on the booking
- Windows package: built by `packaging/windows/build.ps1` into `dist/` (not committed). Tried only on the development laptop. Renewed for M14; the `data` folder of the first release was moved to it and works
- Permanent JDK 21 and MySQL 8.4.9 install still waits on the Windows prompt. M1 was verified with temporary portable copies

## Environments
- Local: see README.md. Preview and production: not set up
- Repository: https://github.com/m7md-ib/staybase (public). CI runs all tests on every push to main; first run passed 2026-12-23
