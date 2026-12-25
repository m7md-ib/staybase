# Quality results

One row for every quality requirement in the [PRD](../product/prd.md), first checked on 2026-12-24 with Java 21,
Spring Boot 4.2.1 and MySQL 8.4.9 on one Windows 11 laptop (12 logical CPUs, 8 GB memory).
"Partly" and "Not proven" mean exactly that.

**Second release, 2026-12-25:** all 227 automated tests, the browser and accessibility checks (N7, N8) and the library
check were repeated for this release. The Windows package was started from nothing, and with the data of the first
release. The load test, backup and restore times (N1, N2, N4, N5) are those of the first release.

| ID | Requirement | Result | Evidence |
|---|---|---|---|
| N1 | 95% of requests within 3 s | Pass | 95% within 0.1 s, slowest 0.84 s |
| N2 | 500 concurrent users within 3 s | Pass on this laptop | Load test below; server, database and test shared one computer |
| N3 | 99.9% availability | Not proven | Needs months of hosting. After the program was killed, the next start recovered by itself |
| N4 | 99% of booking transactions succeed | Pass | 433 of 434 under load; one was refused and the guest got the form back, as when a room was just taken. 0 double bookings |
| N5 | Daily backup, restore within 4 hours | Pass, small data | Backup 1 s, restore 4 s, all compared tables identical. Automatic every 24 hours while the site runs, else at the next start (added 2026-12-25; a due, a failed and a restored automatic backup were tried) |
| N6 | New guest books within 5 minutes | Not tested | Needs people who have not seen the system |
| N7 | Arabic (RTL) and English | Pass | Every audited page in both; both text files have the same keys |
| N8 | Chrome, Safari, Firefox, phones | Partly | Chrome 158 and Edge 159: 49 pages in 2 languages at 4 widths, without accessibility findings by axe; a full paid booking in the first release. Firefox, Safari and real phones not tested |
| N9 | Authentication, hashed passwords | Pass | Automated tests; bcrypt |
| N10 | Access by role on the server | Pass | Automated tests for each role and for other guests' bookings |
| N11 | Logout after 15 idle minutes | Pass | Automated test; also tried in a browser with a shorter limit |
| N12 | User manual | Pass | [Arabic manual](../manual/StayBase-manual-ar.pdf) |
| N13 | Java and MySQL | Pass | |
| N14 | Coding standards | Pass | The build fails on unformatted code |
| N15 | Bank payment gateway | Simulated | Signed results behind `PaymentGateway`; never tried with a real provider |
| N16 | Local data protection law | Not reviewed | Needs a lawyer. No feature yet to delete or export a guest's data |
| N17 | PCI DSS | Not claimed | No page has a card number field |
| N18 | Personal data encrypted, not shared | Partly | ID numbers and allergies AES-256-GCM. HTTPS only matters, and is required, once hosted |
| N19 | No marketing without consent | Pass | There are no marketing features |
| N20 | Only the last 4 card digits | Pass | The only card column holds 4 characters |
| N21 | Never keep the CVV | Pass | No field or column for it |

## Load test
500 guests registered and logged in, then all browsed, searched and booked for 40 seconds with 1 to 3 seconds between
steps. The per-address limit on account forms was raised for it, because all guests shared one address. Logging in
happened before the measured part. Emails were written to files. Repeat it with `src/test/load/load-test.mjs`.

| Request | Count | Median | 95% | Slowest |
|---|---|---|---|---|
| Home | 3,408 | 6 ms | 92 ms | 844 ms |
| Search | 3,408 | 13 ms | 128 ms | 844 ms |
| My bookings | 3,408 | 5 ms | 27 ms | 638 ms |
| Alerts | 3,408 | 2 ms | 13 ms | 316 ms |
| Booking page | 434 | 15 ms | 202 ms | 740 ms |
| Book | 434 | 31 ms | 207 ms | 498 ms |
| Card page | 433 | 3 ms | 153 ms | 240 ms |
| Pay | 433 | 15 ms | 150 ms | 386 ms |
| **All** | **15,366** | **6 ms** | **96 ms** | **844 ms** |

319 requests per second, no failed request.

## Not covered
Real mail server, real payment provider, a computer other than the development laptop, screen reader use by a person.
