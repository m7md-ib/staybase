# StayBase

Hotel management system: Java 21, Spring Boot, Thymeleaf, MySQL 8.4.
Requirements: [docs/product/prd.md](docs/product/prd.md). Plan: [docs/plan.md](docs/plan.md).

University project. **Working now:** accounts with three roles, rooms, seasonal prices, the reception room
board, guest records, booking online and at the desk, change, cancellation, refunds, emails, check-in, check-out,
invoice and cleaning, room service with notifications, kitchen page, dish QR codes, gym, pool, spa and tour bookings,
guest preferences and reviews, employee shifts, tasks and evaluations, room log, expenses by day, reports and hotel
details, in Arabic and English.

[User manual (Arabic)](docs/manual/StayBase-manual-ar.pdf) · [ER diagram and tables](docs/architecture/er-diagram.md) · [UML diagrams](docs/architecture/uml-diagrams.md) · [Quality results](docs/quality/results.md) ·
[Security review](docs/security/review.md)

Online payment is a simulation: the `dev` profile has a test payment page with test cards, and no real card
or money is used. Without `dev`, guests can search, but book through reception, until a provider is added
behind `PaymentGateway`.

## Run on Windows
1. Install JDK 21 and MySQL 8.4, and finish MySQL setup with MySQL Configurator.
2. In MySQL, as root, create the database and its user. Choose your own password:

   ```sql
   CREATE DATABASE staybase CHARACTER SET utf8mb4;
   CREATE DATABASE staybase_test CHARACTER SET utf8mb4;
   CREATE USER 'staybase'@'localhost' IDENTIFIED BY '<your password>';
   GRANT ALL ON staybase.* TO 'staybase'@'localhost';
   GRANT ALL ON staybase_test.* TO 'staybase'@'localhost';
   ```
3. In PowerShell, in this folder:

   ```powershell
   $env:STAYBASE_DB_PASSWORD = Read-Host "Database password"
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```
4. Open http://localhost:8080. Tables are created on first start. The `dev` profile adds a sample hotel
   with ten rooms, a summer season and a room service list.
5. First manager: open the newest file in `dev-mail`, follow its link and choose a password. The `dev`
   profile writes every email there instead of sending it. Expired link: use "Forgot your password?"
   with `manager@example.com`.

## Windows package without installation
`packaging/windows/build.ps1` puts the program, a small Java and MySQL into one folder with `start.bat`, `backup.bat`
and `restore.bat`. It is a demo for one computer:

```powershell
.\mvnw.cmd package
powershell -ExecutionPolicy Bypass -File packaging\windows\build.ps1 -Jdk "<JDK 21 folder>" -Mysql "<MySQL 8.4 folder>" -Out dist\StayBase
```

## Settings
| Variable | Default |
|---|---|
| `STAYBASE_DB_URL` | `jdbc:mysql://localhost:3306/staybase` |
| `STAYBASE_DB_USER` | `staybase` |
| `STAYBASE_DB_PASSWORD` | none, required |
| `STAYBASE_BASE_URL` | `http://localhost:8080`, used in emailed links |
| `STAYBASE_MANAGER_EMAIL`, `STAYBASE_MANAGER_PHONE` | none; creates the first manager if there is none |
| `STAYBASE_ID_KEY` | none, required without `dev`: 32 random bytes in Base64 that encrypt ID numbers and allergies. Losing it makes them unreadable |
| `STAYBASE_SMTP_HOST`, `_PORT`, `_USER`, `_PASSWORD`, `STAYBASE_MAIL_FROM` | mail server, not used by `dev` |

Migrations can use their own database user: set `SPRING_FLYWAY_USER` and `SPRING_FLYWAY_PASSWORD`. Then
`STAYBASE_DB_USER` needs only `SELECT`, `INSERT`, `UPDATE` and `DELETE`.

## Test
`.\mvnw.cmd test` runs tests that need no database. For all tests, use the test database.
They delete its accounts, rooms and bookings, and refuse to run on a database whose name does not end in `_test`:

```powershell
$env:STAYBASE_DB_URL = "jdbc:mysql://localhost:3306/staybase_test"
.\mvnw.cmd verify
```

## Code layout
One package per feature under `com.staybase`; `shared` holds common configuration. Database changes
are new files in `src/main/resources/db/migration`; never edit one that has already run.
