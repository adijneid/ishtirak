# Ishtirak — client-server billing for neighbourhood generator operators

CSIS231 midterm project (Adriana Jneid). A JavaFX desktop client and a Spring Boot REST server backed by
PostgreSQL. The operator (admin) and the collectors use it to manage zones, subscribers and meters, record the
ministry's monthly tariff, enter meter readings, generate monthly invoices, collect payments and follow arrears.

**Contents**

1. [Project structure](#1-project-structure)
2. [Technologies and third-party libraries](#2-technologies-and-third-party-libraries)
3. [Setup instructions](#3-setup-instructions)
4. [Database schema](#4-database-schema)
5. [API endpoints](#5-api-endpoints)
6. [Using the client (frontend)](#6-using-the-client-frontend)
7. [Tests](#7-tests)
8. [Features added beyond the proposal](#8-features-added-beyond-the-proposal)

---

## 1. Project structure

```
ishtirak/                      Maven parent (pom.xml) with three modules
├── common/   shared DTO records and enums (org.example.ishtirak.common)
│             used by BOTH the server and the client, so the JSON always matches
├── server/   Spring Boot REST API (org.example.ishtirak.server)
│   ├── controller   REST endpoints ("routers"): URL, HTTP method, status code, @Valid
│   ├── service      business rules and transactions (BillingCalculator holds the billing formula)
│   ├── repository   Spring Data JPA interfaces (queries)
│   ├── model        JPA entities, one per table
│   ├── mapper       entity <-> DTO conversion (@Component)
│   ├── exception    typed exceptions + GlobalExceptionHandler (@RestControllerAdvice)
│   ├── security     login tokens, AuthInterceptor, @AdminOnly
│   └── resources/db/migration (schema + users)   resources/db/seed (demo data)
└── client/   JavaFX MVC client (org.example.ishtirak.client), FXML views in resources
```

The layout follows the course sample (`api` and `javafx` projects): same package names, record DTOs with Bean
Validation, `@Component` mappers, constructor injection, Lombok entities, and `SceneManager` + `Launcher` +
`xxx-view.fxml` files on the client.

Request flow: **JavaFX controller → ApiClient (HTTP + JSON) → REST controller → service → repository → PostgreSQL**.

## 2. Technologies and third-party libraries

| Area | Technology / library | Version | Used for |
|---|---|---|---|
| Language | Java | 17 | all modules |
| Build | Maven (+ Maven Wrapper `mvnw`) | 3.8+ | multi-module build |
| Versioning | Git | — | source control |
| Server | Spring Boot (`spring-boot-starter-web`) | 4.1.1 | REST controllers, embedded Tomcat, JSON |
| Server | Spring Data JPA + Hibernate (`spring-boot-starter-data-jpa`) | via Spring Boot | entities and repositories |
| Server | Spring Boot Validation (Hibernate Validator, Jakarta Bean Validation) | via Spring Boot | `@Valid`, `@NotBlank`, `@Positive`, ... on request DTOs |
| Server | Flyway (`spring-boot-starter-flyway`, `flyway-database-postgresql`) | via Spring Boot | creates the schema and seed data at start-up |
| Server | PostgreSQL JDBC driver | via Spring Boot | database connection |
| Server | Spring Security Crypto | via Spring Boot | BCrypt password hashing (no full Spring Security) |
| Server | Lombok | via Spring Boot | `@Getter` / `@Setter` on entities |
| Database | PostgreSQL | 14+ (tested on 18) | persistent storage |
| Client | JavaFX (`javafx-controls`, `javafx-fxml`) | 21.0.6 | desktop UI, FXML views |
| Client | Jackson (`jackson-databind`, `jackson-datatype-jsr310`) | 2.21.2 | JSON (de)serialisation, Java dates |
| Client | Java `java.net.http.HttpClient` | JDK | HTTP calls to the server |
| Client | JavaFX printing (`javafx.print.PrinterJob`) | 21.0.6 | printing receipts, invoices and the cash-up sheet (no extra library) |
| Common | Jakarta Validation API | 3.1.1 | validation annotations on the shared DTOs |
| Tests | JUnit 5, Spring Boot Test | via Spring Boot | unit and integration tests |
| Tools | IntelliJ IDEA, pgAdmin / psql | — | development, database inspection |

## 3. Setup instructions

### 3.1 Requirements

* JDK 17 or newer. Do **not** keep a JDK copy inside the project folder.
* Maven 3.8+ (or use `./mvnw` / `mvnw.cmd`, no install needed)
* PostgreSQL 14+ running on `localhost:5432`

### 3.2 Create the databases (once)

```sql
-- in psql or pgAdmin, as the postgres user
CREATE DATABASE ishtirak_db;     -- used by the application
CREATE DATABASE ishtirak_test;   -- used by the automated tests (real PostgreSQL, not H2)
```

Default credentials are `postgres` / `postgres`. If yours differ, set environment variables before running:
`DB_USERNAME`, `DB_PASSWORD` (and optionally `DB_URL`, `TEST_DB_URL`, `TOKEN_SECRET`).

You do **not** create tables by hand: Flyway creates the 8 tables, constraints and seed data at server start.

### 3.3 Build and run

```bash
mvn clean install -DskipTests              # builds common, server, client
java -jar server/target/server-1.0-SNAPSHOT.jar
# wait for "Started IshtirakApplication", then in a second terminal:
cd client && mvn javafx:run
```

In IntelliJ: open the root `pom.xml`, run `IshtirakApplication` (server), then run the client with the Maven
goal `javafx:run` in the `client` module (or the `Launcher` class).

The server listens on port 8080. The client calls `http://localhost:8080` by default; change it with
`-Dishtirak.api.url=http://host:port`.

### 3.4 Accounts (seeded by `V2__seed_users.sql`, BCrypt hashes)

| Username  | Password     | Role                                   |
|-----------|--------------|----------------------------------------|
| admin     | admin123     | ADMIN — everything                     |
| collector | collector123 | COLLECTOR — subscribers (read), readings, invoices, payments |
| former    | disabled123  | disabled account (login gives 403 ACCOUNT_DISABLED) |

Change these passwords before any real use: each user can do it on the **My password** screen, and the
administrator can add more users, disable accounts and reset forgotten passwords on the **Users** screen.

### 3.5 Demo data (`db/seed`, development database only)

`V100__demo_data.sql` provides the original six subscribers and the February, June and August 2026
ministry tariffs reported by L'Orient Today (30,244 / 41,973 / 48,241 LBP/kWh). `V101__expanded_demo_data.sql`
adds 15 fictional subscriber accounts, 15 meters, two zones, July/September/October demo tariffs and
July–October reading history. One August reading stays missing; October has readings ready for a new billing
run. Historical bills include void, unpaid, partial and paid examples with cash and transfer receipts, so
invoice filters, payment history, dashboard totals and arrears have data immediately.

The October tariff and the July/September demo tariffs are illustrative values, not ministry rates. V101 is a
one-time Flyway seed migration: after adding it to an existing install, restart the server once to load it.

To start over with a clean demo database: drop and recreate `ishtirak_db`, then start the server.

## 4. Database schema

The schema is created by Flyway from `server/src/main/resources/db/migration/V1__create_schema.sql`
(users are added by `V2__seed_users.sql`). Hibernate only *validates* that the entities match it
(`spring.jpa.hibernate.ddl-auto=validate`), because CHECK constraints and the partial unique index below cannot
be generated by Hibernate. All amounts are Lebanese pounds (LBP) stored as whole numbers.

### 4.1 Relationships

```
zone 1 ──< subscriber 1 ──< subscription 1 ──< meter_reading 1 ──< invoice 1 ──< payment
                                                    │                              │
                                     read_by >── app_user ──< received_by ─────────┘
tariff_month ┄┄ meter_reading   (logical join on billing_month, deliberately NOT a foreign key,
                                 because readings may be entered before the ministry publishes the tariff)
```

### 4.2 Tables

| Table | Columns | Keys and constraints |
|---|---|---|
| `app_user` | `user_id` SERIAL, `username` VARCHAR(40), `password_hash` VARCHAR(100), `full_name` VARCHAR(80), `role` VARCHAR(10), `active` BOOLEAN | PK `user_id`; `username` UNIQUE; `role` IN ('ADMIN','COLLECTOR'); `active` DEFAULT TRUE; `password_hash` must be a BCrypt hash (`LIKE '$2%'`) |
| `zone` | `zone_id` SERIAL, `name` VARCHAR(60), `is_rural` BOOLEAN | PK; `name` UNIQUE; `is_rural` DEFAULT FALSE (rural zones get the tariff's uplift) |
| `subscriber` | `subscriber_id` SERIAL, `zone_id` INT, `full_name` VARCHAR(80), `phone` VARCHAR(20), `address` VARCHAR(150), `status` VARCHAR(10), `created_at` TIMESTAMP | PK; FK `zone_id` → zone NOT NULL; `phone` UNIQUE; `status` IN ('ACTIVE','CLOSED') |
| `subscription` | `subscription_id` SERIAL, `subscriber_id` INT, `meter_serial` VARCHAR(30), `amperage` SMALLINT, `initial_reading` NUMERIC(10,1), `start_date` DATE, `end_date` DATE | PK; FK `subscriber_id`; `meter_serial` UNIQUE; `amperage` 5–60 and a multiple of 5; `initial_reading` ≥ 0; `end_date` NULL (active) or ≥ `start_date` |
| `tariff_month` | `tariff_id` SERIAL, `billing_month` DATE, `price_per_kwh`, `fee_5a`, `fee_10a`, `fee_per_extra_5a` NUMERIC(12,0), `rural_uplift_pct` NUMERIC(4,1) | PK; `billing_month` UNIQUE and always the 1st of the month; all prices > 0; uplift 0–100, DEFAULT 10 |
| `meter_reading` | `reading_id` SERIAL, `subscription_id` INT, `billing_month` DATE, `reading_value` NUMERIC(10,1), `read_at` TIMESTAMP, `read_by` INT | PK; FK `subscription_id`; FK `read_by` → app_user; UNIQUE(`subscription_id`, `billing_month`); `reading_value` ≥ 0 |
| `invoice` | `invoice_id` SERIAL, `reading_id` INT, `consumption_kwh` NUMERIC(10,1), `amount_due` NUMERIC(14,0), `issued_at` TIMESTAMP, `voided` BOOLEAN, `void_reason` VARCHAR(200) | PK; FK `reading_id`; **partial unique index** on `reading_id` WHERE `voided = FALSE`; `amount_due` ≥ 0; `void_reason` required when voided |
| `payment` | `payment_id` SERIAL, `invoice_id` INT, `receipt_no` VARCHAR(20), `amount` NUMERIC(14,0), `method` VARCHAR(10), `paid_at` TIMESTAMP, `received_by` INT | PK; FK `invoice_id`; FK `received_by` → app_user; `receipt_no` UNIQUE; `amount` > 0; `method` IN ('CASH','TRANSFER') |

Also: sequence `receipt_no_seq` (receipt numbers such as `RC202611-000001`) and indexes on the foreign keys
used by the reading sheet, the billing run and the reports.

### 4.3 Design notes

* **3NF.** Readings are rows, not month columns; natural keys are UNIQUE constraints on surrogate-key tables; an
  invoice stores neither the subscription nor the month (both come from its reading). Totals paid, balances
  and paid/unpaid status are always computed from `payment`, never stored.
* **Snapshots.** `invoice.consumption_kwh` and `invoice.amount_due` are deliberate copies: an issued bill is a
  financial record and must not change if, for example, a zone's rural flag is edited later. For the same
  reason a month's tariff and its invoiced readings are locked once invoices exist.
* **No duplicate invoices.** The partial unique index allows at most one non-void invoice per reading, so the
  billing run is idempotent even at database level.

## 5. API endpoints

Base URL `http://localhost:8080`. All bodies are JSON; months are written `yyyy-MM` (e.g. `2026-11`), dates
`yyyy-MM-dd`.

### 5.1 Authentication and roles

1. `POST /api/auth/login` with `{"username":"admin","password":"admin123"}` returns
   `{"token":"...","role":"ADMIN","fullName":"Operator Admin","userId":1,"username":"admin"}`.
2. Every other call sends the token in a header: `Authorization: Bearer <token>`.
   A missing or bad token gives **401**; a collector calling an admin-only service gives **403 FORBIDDEN**.

*Deliberate change from the proposal:* the proposal lists zones as admin-only. `GET /api/zones` is open to
collectors because the Monthly readings screen (which collectors use) needs a zone selector and the Subscribers
list needs a zone filter. Creating, renaming and deleting zones remain admin-only.

### 5.2 Error format

Every error, from any endpoint, has the same shape (built by `GlobalExceptionHandler`):

```json
{"status":409,"code":"DUPLICATE_PHONE","message":"Another subscriber already uses phone 70 999 111",
 "fieldErrors":[],"timestamp":"2026-11-02T20:43:10.58"}
```

| Status | Meaning |
|---|---|
| 400 `VALIDATION_ERROR` | Bean Validation failed; `fieldErrors` lists `{field, message}` pairs |
| 401 `INVALID_CREDENTIALS` / `INVALID_TOKEN` | wrong login, or missing / expired token |
| 403 `ACCOUNT_DISABLED` / `FORBIDDEN` | disabled account, or the role may not call this service |
| 404 `NOT_FOUND` / `TARIFF_NOT_FOUND` | unknown id, or no tariff for the month |
| 409 *specific code* | business rule refused the request (codes listed per endpoint below, e.g. `DUPLICATE_PHONE`, `OVERPAYMENT`, `DUPLICATE_USERNAME`, `OWN_ACCOUNT`) |
| 500 `INTERNAL_ERROR` | unexpected failure; generic message, details only in the server log |

Success codes: **200** read or update, **201** create, **204** delete.

### 5.3 Endpoint reference

**Role** column: *all* = admin and collector, *admin* = admin only.

| Method and path | Role | Request | Success response | Errors |
|---|---|---|---|---|
| `POST /api/auth/login` | public | `{username, password}` | 200 `{token, role, fullName, userId, username}` | 400, 401 `INVALID_CREDENTIALS`, 403 `ACCOUNT_DISABLED` |
| `POST /api/auth/password` | all | `{currentPassword, newPassword}` | 204 (own password changed) | 400 (current password wrong, new one shorter than 6 characters or unchanged), 401 |
| `GET /api/users` | admin | — | 200 `[{id, username, fullName, role, active}]`, administrators first (no password hash is ever sent) | — |
| `POST /api/users` | admin | `{username, fullName, role, password}` | 201 user (enabled) | 400 (username 3–40 lowercase letters/digits/`.-_`, password 6–72 characters), 409 `DUPLICATE_USERNAME` |
| `PUT /api/users/{id}` | admin | `{fullName, role, active}` | 200 user | 400, 404, 409 `OWN_ACCOUNT` (an admin cannot change their own role or disable themselves) |
| `POST /api/users/{id}/password` | admin | `{newPassword}` | 204 (password reset) | 400, 404 |
| `GET /api/zones` | all | — | 200 `[{id, name, isRural, subscriberCount}]` | — |
| `POST /api/zones` | admin | `{name, isRural}` | 201 zone | 400, 409 `DUPLICATE_NAME` |
| `PUT /api/zones/{id}` | admin | `{name, isRural}` | 200 zone | 400, 404, 409 `DUPLICATE_NAME` |
| `DELETE /api/zones/{id}` | admin | — | 204 | 404, 409 `ZONE_IN_USE` |
| `GET /api/subscribers?zoneId&status&search&page&size` | all | query parameters, all optional | 200 `{content:[subscriber], page, size, totalElements, totalPages}` | 400 (bad status), 404 (zone) |
| `GET /api/subscribers/{id}` | all | — | 200 `{subscriber, subscriptions:[...]}` | 404 |
| `POST /api/subscribers` | admin | `{fullName, phone, address, zoneId}` | 201 `{id, fullName, phone, address, zoneId, zoneName, status, createdAt, balance}` | 400 (phone format), 404 (zone), 409 `DUPLICATE_PHONE` |
| `PUT /api/subscribers/{id}` | admin | same as POST | 200 subscriber | 400, 404, 409 `DUPLICATE_PHONE` |
| `PATCH /api/subscribers/{id}/close` | admin | — | 200 subscriber (status `CLOSED`) | 404, 409 `HAS_OPEN_ITEMS` (active meter or balance > 0) |
| `GET /api/subscriptions/{id}` | admin | — | 200 subscription | 404 |
| `POST /api/subscriptions` | admin | `{subscriberId, meterSerial, amperage, initialReading, startDate}` | 201 `{id, subscriberId, meterSerial, amperage, initialReading, startDate, endDate, active}` | 400 (amperage 5–60, multiple of 5), 404, 409 `SUBSCRIBER_CLOSED` / `DUPLICATE_METER` |
| `PUT /api/subscriptions/{id}` | admin | same as POST (change meter or amperage) | 200 subscription | 400, 404, 409 `DUPLICATE_METER` |
| `PATCH /api/subscriptions/{id}/end` | admin | `{endDate}` | 200 subscription | 404, 409 `INVALID_END_DATE` |
| `GET /api/tariffs` | admin | — | 200 `[{id, billingMonth, pricePerKwh, fee5a, fee10a, feePerExtra5a, ruralUpliftPct, locked}]` | — |
| `POST /api/tariffs` | admin | `{billingMonth, pricePerKwh, fee5a, fee10a, feePerExtra5a, ruralUpliftPct}` | 201 tariff | 400 (prices > 0, uplift 0–100), 409 `DUPLICATE_MONTH` |
| `PUT /api/tariffs/{id}` | admin | same as POST | 200 tariff | 400, 404, 409 `DUPLICATE_MONTH` / `TARIFF_LOCKED` |
| `GET /api/readings/sheet?month&zoneId` | all | both required | 200 `[{subscriptionId, subscriberId, subscriber, meterSerial, amperage, previousReading, currentReading, invoiced}]` | 400, 404 (zone) |
| `POST /api/readings/batch` | all | `{month, entries:[{subscriptionId, value}]}` | 200 `{saved, rejected:[{subscriptionId, code, message}], warnings:[...]}` | 400 (month missing or in the future). Per row: `NOT_FOUND`, `INACTIVE`, `READING_BELOW_PREVIOUS`, `READING_LOCKED`; warning `HIGH_CONSUMPTION` (> 3× the 3-month average). Valid rows are saved even if others are rejected |
| `POST /api/billing/runs` | admin | `{month}` | 200 `{month, created, skipped, missingReadings:[...], totalBilled}` | 400, 404 `TARIFF_NOT_FOUND`. One transaction; running it again skips readings already invoiced |
| `GET /api/invoices?month&subscriberId&status` | all | query parameters, all optional; status `UNPAID`/`PARTIAL`/`PAID`/`VOID` | 200 `[{id, subscriberId, subscriber, zone, month, meterSerial, kwh, amountDue, paid, balance, status, issuedAt, voidReason}]` | 400, 404 (subscriber) |
| `GET /api/invoices/{id}/payments` | all | — | 200 `[{paymentId, invoiceId, receiptNo, amount, method, paidAt, receivedBy}]` | 404 |
| `POST /api/invoices/{id}/void` | admin | `{reason}` | 200 invoice | 400, 404, 409 `INVOICE_HAS_PAYMENTS` / `INVOICE_VOID` |
| `POST /api/invoices/{id}/payments` | all | `{amount, method}` (`CASH` or `TRANSFER`) | 201 `{paymentId, receiptNo, newBalance}` | 400, 404, 409 `INVOICE_VOID` / `OVERPAYMENT`. The invoice row is locked (`SELECT … FOR UPDATE`) to stop double payment |
| `GET /api/reports/dashboard?month` | admin | month required | 200 `{month, billed, collected, outstanding, collectionRate, missingReadings, zones:[{zoneId, zone, billed, collected}]}` | 400 |
| `GET /api/reports/arrears?zoneId` | admin | zoneId optional | 200 `[{subscriberId, subscriber, phone, zone, unpaidInvoices, balance}]`, largest balance first | 404 (zone) |
| `GET /api/reports/cashup?date` | admin | date required, `yyyy-MM-dd` | 200 `{date, cash, transfer, total, payments, collectors:[{userId, collector, cash, transfer, total, payments, firstReceipt, lastReceipt}]}` | 400 (date missing or badly formatted) |

### 5.4 Billing formula

Implemented once, in `server/.../service/BillingCalculator.java`:

```
consumption = current reading − previous reading   (initial_reading for the first month)
energy      = consumption × price_per_kwh × (1 + rural_uplift_pct / 100 if the zone is rural)
fixedFee    = fee_5a                                          for 5 A
            = fee_10a                                         for 10 A
            = fee_10a + ((amperage − 10) / 5) × fee_per_extra_5a   above 10 A
amount_due  = energy + fixedFee   (rounded to whole LBP)
```

Example: rural zone, 15 A, 50 kWh, tariff 50,000/kWh, fee_10a 700,000, extra 300,000:
`50 × 50,000 × 1.10 + (700,000 + 300,000) = 3,750,000 LBP`.

### 5.5 Trying the API by hand

```bash
TOKEN=$(curl -s -H "Content-Type: application/json" -X POST localhost:8080/api/auth/login \
  -d '{"username":"admin","password":"admin123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/zones
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/api/reports/dashboard?month=2026-10"
```

## 6. Using the client (frontend)

Start the server first, then the client (section 3.3). After login, the main window shows a side menu on the
left and the selected screen in the centre. Menu items the user's role cannot use are hidden (a collector sees
Subscribers, Monthly readings, Payment counter and My password). **The billing month chosen on one screen is remembered and
reused by the others**, so you rarely have to pick it twice.

General behaviour on every screen:

* Server calls run in the background; a progress indicator spins and the action buttons are disabled meanwhile.
* Invalid input (400) is shown in red under the matching field.
* A refused action (409) opens an alert explaining the problem in plain language.
* If the session expires (401) you are sent back to the login screen.
* If the server is unreachable, a banner appears at the top with a **Retry** button.
* Destructive actions (close subscriber, void invoice, billing run) always ask for confirmation.

| Screen | Who | How to use it |
|---|---|---|
| **Login** | all | Type the username and password (see 3.4) and click **Log in**. **Clear** empties the form. |
| **Dashboard** | admin | Pick a month: the cards show *Billed*, *Collected*, *Outstanding*, *Collection rate* and *Meters without a reading*; the bar chart compares billed and collected per zone. **Refresh** reloads. |
| **Subscribers** | admin (collector: read only) | Search by name or phone and filter by zone/status; use **Previous/Next** to page. To add: click **New**, fill *Full name*, *Phone* (e.g. `03 123456`), *Address*, *Zone*, then **Save subscriber**. To edit: select a row, change the form, save. **Close subscriber** works only when the subscriber has no active meter and no balance. Double-click a row (or **Open details**) for the details screen. |
| **Subscriber details** | admin | Three tabs. *Profile*: contact data and balance. *Meters*: add a meter (**Add meter** with serial, amperage, initial reading, start date), change amperage (select it, edit, **Save changes**), or end it (*End date* + **End subscription**). *Invoices and payments*: all bills with paid and remaining amounts; select one to see its payments; **Print invoice** prints a copy for the subscriber; **Void invoice** asks for a reason (only for invoices without payments). **Back to subscribers** returns. |
| **Monthly readings** | all | Choose the month and the zone, click **Load zone**. Each meter shows its *Previous* reading; double-click the *Current* cell and type the new value (move between rows freely). Click **Save readings**: valid rows are saved, **red** rows were rejected (the *Check* column says why, e.g. below the previous reading), **amber** rows were saved but look unusually high. Invoiced readings are locked. |
| **Tariffs** | admin | The table lists every month's tariff. Click **New**, choose the month and enter *Price per kWh*, *Fee 5 A*, *Fee 10 A*, *Each extra 5 A* and *Rural uplift %* from the ministry's announcement, then **Save tariff**. Select a row to correct it; months that are already invoiced are shown as locked and cannot be edited. |
| **Billing run** | admin | Pick the month and click **Check readings** to list meters still missing a reading. Click **Generate invoices** and confirm; a summary shows how many invoices were created or skipped and the total billed. Running it again for the same month never creates duplicates. |
| **Payment counter** | all | Type a subscriber's name or phone and click **Find**, select the subscriber, then select one of their open invoices. Enter the *Amount (LBP)* (partial payments allowed, up to the balance) and the *Method* (cash or transfer), click **Record payment**: the receipt number and new balance are shown. **Print receipt** then prints the receipt to hand to the subscriber. |
| **Arrears** | admin | Lists subscribers who still owe money, largest balance first, with their number of unpaid invoices. Filter by zone; **Refresh** reloads. |
| **Daily cash-up** | admin | Pick a day (today by default). The cards show the cash to hand over, the transfers, the total and the number of payments; the table gives one row per collector with their cash, transfers, payment count and receipt range. At the end of the day, compare each collector's cash with the money they hand over. **Print cash-up sheet** prints the report with a signature line per collector. |
| **Zones** | admin | Add a zone (**New**, *Name*, tick *rural* if the 10% uplift applies, **Save zone**), rename one (select, edit, save) or **Delete** it (refused while subscribers belong to it). |
| **Users** | admin | Lists every account. To add one: **New**, fill *Username*, *Full name*, *Role* and an *Initial password*, then **Save user**. Select a user to rename them, change their role or untick *Account enabled* to disable the account (the user is refused at once, even if logged in). **Reset password** sets a new password for someone who forgot theirs. Users are never deleted, so readings and payments keep their author. You cannot change your own role or disable yourself. |
| **My password** | all | Type the current password, the new one twice, and click **Change password**. |

**Log out** at the bottom of the menu returns to the login screen.

**Printing.** Receipts, invoices and the cash-up sheet open the system printer dialog. On Windows, choose
*Microsoft Print to PDF* to save the document as a PDF file instead of printing it.

### Suggested demo walkthrough

1. Log in as `admin` / `admin123`. Look at the Dashboard for September 2026 and the Arrears report.
2. Open Subscribers → a subscriber's details → *Invoices and payments* to see paid, partial and void bills.
3. Tariffs: the October 2026 tariff is still editable (not invoiced yet).
4. Billing run for October 2026: check readings, generate invoices, then run it again to show nothing is duplicated.
5. Log out, log in as `collector` / `collector123`: enter readings for November in Monthly readings, then take a
   partial payment at the Payment counter, note the receipt number and click **Print receipt**.
6. Log back in as `admin`: open **Daily cash-up** to see that payment under the collector's name, and print the sheet.
7. In **Users**, add a new collector, log in with it, then disable it from the admin session and show that it is
   refused immediately.

## 7. Tests

```bash
mvn test        # needs PostgreSQL running and the ishtirak_test database
```

* `BillingCalculatorTest` — the formula alone: 5 A, 10 A, >10 A, rural, non-rural, first month, later month, rounding.
* `*IntegrationTest` — the real server on a random port, real HTTP + JSON, real PostgreSQL (`ishtirak_test`):
  every documented error code, idempotent billing run, partial unique index, row lock on concurrent payments,
  billed − collected = outstanding.
* `UserIntegrationTest` — creating users (BCrypt-hashed, can then log in), `DUPLICATE_USERNAME`, username and
  password validation, disabling an account locks out its existing token, promoting a collector takes effect at
  once, `OWN_ACCOUNT`, password reset, changing one's own password (current password checked), admin-only access.
* `CashupIntegrationTest` — cash and transfer totals per collector with receipt ranges, only the requested day
  counted, empty day gives zeros, date validation, admin-only access.
* `GlobalExceptionHandlerTest` — the shared error shape, including the generic 500 response.
* Client tests — JSON contract with the server (including the user and cash-up DTOs), connection-loss handling,
  and `PrintingTest`: the content of the printed receipt, invoice and cash-up sheet.

Each test starts from empty business tables, and the three seeded users are restored, so tests never depend on
each other.

## 8. Features added beyond the proposal

Implemented for the midterm on top of the proposal's ten views, following the same layers
(DTO in `common` → controller → service → repository, then an FXML view and controller):

| Feature | Why it is useful | Server | Client |
|---|---|---|---|
| **User management** | The operator can hire or let go of collectors without editing the database: add accounts, change roles, disable access instantly, reset forgotten passwords. Every user can change their own password. | `UserController`, `UserService`, `UserMapper`; `POST /api/auth/password` in `AuthController`/`AuthService` | `users-view.fxml` + `UsersController`, `password-view.fxml` + `PasswordController` |
| **Daily cash-up** | At the end of the day the operator checks the cash each collector hands over against the receipts they issued. | `GET /api/reports/cashup` in `ReportController`/`ReportService`, aggregate query in `PaymentRepository` | `cashup-view.fxml` + `CashupController` |
| **Printing** | A paper receipt for the subscriber, a copy of an invoice when a bill is disputed, and a signed cash-up sheet. | — (uses existing data) | `Printing` (document content + JavaFX `PrinterJob`), buttons on Payment counter, Subscriber details and Daily cash-up |

No schema change was needed: the features use the existing `app_user` and `payment` tables.
