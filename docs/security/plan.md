# Security plan

**Protect most:** ID numbers, accounts, payments, and guests' whereabouts (booking details).

| Threat | Control |
|---|---|
| Guest opens another guest's booking | Ownership checked on the server for every record; tests per role |
| Password guessing | Lock after 5 failures for 15 minutes; per-address rate limit; same message for unknown account and wrong password |
| Lock used to block a real guest | Accepted: the SRS requires it; password reset clears the lock |
| Stolen database | Passwords hashed with bcrypt; ID numbers and allergies encrypted with AES-GCM, key kept outside the database |
| Card data leak | Card is entered on the provider's page; only reference and last 4 digits stored |
| Forged or repeated payment result | Signature check, amount check, idempotency key |
| Reset link abuse | Random token, stored hashed, single use, 30 minutes; same reply whether or not the email exists |
| Desk guest record claimed by a stranger | Registering never links records automatically; reception links after seeing ID |
| Forged forms, script injection, SQL injection | CSRF tokens, escaped templates, parameterised queries, content security policy |
| Shared desk computer | Logout after 15 minutes idle; HttpOnly, Secure, SameSite cookies |
| Too much database power | App user has data rights only; migrations use a separate user |

**Known limits after M2:** email addresses are not verified at registration (not in the SRS), and
registration reveals that an email is already used. The request limit is kept in memory and uses the
connection address, so it must be reviewed if the app runs behind a proxy. M7 notification polling
must not keep an idle session alive.

Logs never contain passwords, tokens, ID numbers or card data. HTTPS is required once hosted.

**Checked before release:** role and ownership tests, dependency audit, secret scan, OWASP Top 10
review. **Not claimed:** PCI DSS certification or legal compliance.
