# Project State

> Single source of truth for progress across sessions. Read first, update at every change.

- **Project:** StayBase: web system for running one hotel (bookings, stays, payment, room service)
- **Current stage:** 4 Build, M5 in progress
- **Next step:** Build M5 on `feat/payment`: online booking, fake gateway, holds, refunds, desk payments
- **Waiting on user:** Windows permission prompt for the permanent JDK/MySQL install; submission date and required Java technology

## Gates
| Gate | Status | Date | Notes |
|---|---|---|---|
| G1 Discover (PRD, scope) | approved | 2026-12-22 | docs/product/prd.md |
| G2 Design | approved | 2026-12-22 | Direction A |
| G3 Plan | approved | 2026-12-23 | |
| G4 Build milestones | in progress | | M1: approved 2026-12-23; M2: approved 2026-12-23; M3: approved 2026-12-23; M4: approved 2026-12-23; M5: in progress |
| G5 Verify | pending | | |
| G6 Production deploy approval | pending | | |

## Key decisions
- 2026-12-22: Deliverable is a full working system, not documentation only (user)
- Fixed by SRS: Java and MySQL
- Approved 2026-12-22: Spring Boot + Thymeleaf (ADR 0001), night rows against double booking (ADR 0002)
- 2026-12-23: The project is a university demo and is shown to the instructor through a public GitHub repository, without hosting (user)
- 2026-12-23: All nine milestones stay; a reduced scope was offered and declined (user)

## Open issues and risks
- V1 schema verified on MySQL 8.4.9 (2026-12-23). Slide ERD errors it corrects:
  Guest-Booking cardinality reversed; Booking drawn as weak
  entity; room status split into 3 columns; Payment 1:1; no junction tables for food/services;
  Food_type as primary key; QR_code in Payment; no roles, invoice, seasonal rates or ID number
- A room can go out of service with upcoming bookings: the manager gets their number and reception sees a
  warning on each booking. A capacity below that of an upcoming booking is refused
- For M6: check-in must lock the room row (`RoomRepository.findAndLock`)
  and refuse any room that is not Available
- No screen for hotel details yet (name, currency, tax): a hotel without sample data needs one SQL row. Decide by M9
- Permanent JDK 21 and MySQL 8.4.9 install still waits on the Windows prompt. M1 was verified with temporary portable copies

## Environments
- Local: see README.md. Preview and production: not set up
- Repository: https://github.com/m7md-ib/staybase (public). CI runs all tests on every push to main; first run passed 2026-12-23
