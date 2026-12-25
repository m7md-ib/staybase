# Security review, 2026-12-24

Scope: all code, settings, shipped libraries and the whole Git history, against the [plan](plan.md) and the OWASP Top 10.
Done by the development side, not by an independent tester.

## Found and fixed
| Severity | Finding | Fix |
|---|---|---|
| Critical in general, not reachable here | Tomcat 11.0.27 had a published vulnerability in its rewrite rules (CVE-2026-118028), which StayBase does not use | Spring Boot 4.2.1, which brings 11.0.30 |
| Medium | `/webhooks/payment` needs no login and read a message of any size into memory | At most 64 KB; test added |
| Low | The plan promised a separate database user for migrations, but the README did not explain it | README, tried with a data-only user |

## Checked, no problem found
- **Access:** each path belongs to one role; every booking is looked up for the signed-in guest; other roles are refused by tests.
- **Injection:** parameterised SQL only; no unescaped template output; content policy allows no inline or foreign scripts.
- **Login:** bcrypt, lock after 5 failures, address limit, same answer for unknown accounts, new session on login, 15 minutes idle.
- **Links by email:** 256 random bits, stored hashed, single use, short lived; the address never comes from the request.
- **Payment:** results are signed; amount and currency are compared; repeats and late results are safe.
- **Data:** ID numbers, and since M10 allergies, encrypted with the key outside the database; logs and error pages show no personal data or internals.
- **Employees (M11):** salaries and evaluations are only on manager pages; employees change only their own tasks.
- **Activities and menu (M13):** guests book only for their own stay; the menu is public and shows only offered dishes.
- **Secrets:** none in the code or in any earlier commit.
- **Libraries:** 86 shipped libraries compared with OSV; one finding, fixed above. One Spring Boot tool file could not be matched. Repeated on
  2026-12-25 for the second release, with ZXing core 3.5.4: all 88 shipped libraries, no known findings.

## Accepted risks
- Registration shows that an email is already used, and addresses are not verified.
- The limit of 3 unpaid bookings can be passed by sending several at the same instant. They still end after 15 minutes.
- The Windows package is a demo: payment is simulated, emails with working links are files, and the database password lies in
  its `data` folder. It listens on its own computer only. Never use it for real guests.

## Before hosting
Use HTTPS, run without the `dev` profile, set `server.forward-headers-strategy` behind a proxy (secure cookie, address
limit), use separate database users, keep `STAYBASE_ID_KEY` in a secret store, and repeat the library check.
