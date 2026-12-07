# Ishtirak — client-server billing for neighbourhood generator operators

CSIS231 final project (Adriana Jneid). A JavaFX desktop client and a Spring Boot server (REST + gRPC) backed by
PostgreSQL. The operator (admin) and the collectors use it to manage zones, subscribers and meters, record the
ministry's monthly tariff, enter meter readings, generate monthly invoices, collect payments and follow arrears.

**Contents**

1. [Project structure](#1-project-structure)
2. [Technologies and third-party libraries](#2-technologies-and-third-party-libraries)
3. [Setup instructions](#3-setup-instructions)
4. [Database schema](#4-database-schema)
5. [REST API](#5-rest-api)
6. [gRPC services](#6-grpc-services)
7. [Architecture, threading and concurrency](#7-architecture-threading-and-concurrency)
8. [Security, validation and error handling](#8-security-validation-and-error-handling)
9. [Using the client (frontend)](#9-using-the-client-frontend)
10. [Tests](#10-tests)
11. [Technical documentation (Javadoc)](#11-technical-documentation-javadoc)
12. [Apache Kafka: domain events and the audit consumer](#12-apache-kafka-domain-events-and-the-audit-consumer)
13. [What changed from the midterm to the final project](#13-what-changed-from-the-midterm-to-the-final-project)

---

## 1. Project structure

```
ishtirak/                      Maven parent (pom.xml) with three modules; docker-compose.yml starts Kafka
├── common/   shared by the server and the client
│   ├── src/main/java   request/response DTO records and enums, ONE PACKAGE PER FEATURE
│   │                   (auth, user, zone, subscriber, subscription, tariff, reading, billing,
│   │                    invoice, payment, report; dto = error body and page wrapper)
│   └── src/main/proto  the .proto files; the protobuf Maven plugin generates the gRPC stubs
├── server/   Spring Boot server (org.example.ishtirak.server), PACKAGE BY FEATURE
│   ├── zone/           Zone (entity), ZoneRepository, ZoneService, ZoneMapper,
│   │                   ZoneController (REST), ZoneGrpcService (gRPC)
│   ├── subscriber/  subscription/  tariff/  reading/  invoice/  payment/  user/
│   │                   same idea: each feature owns its controller, service, repository,
│   │                   entity and mapper (its DTOs are in common/<feature>)
│   ├── billing/  report/  auth/    processes over the data of the features above: controller
│   │                   and service (billing also a BillingCalculator), no table of their own,
│   │                   so no entity, repository or mapper
│   ├── event/          domain events: DomainEvents, KafkaEventPublisher (producer),
│   │                   AuditConsumer -> AuditService -> AuditEventRepository (consumer),
│   │                   AuditController (GET /api/audit for the Audit log screen)
│   ├── security/       SecurityConfig, JwtService, JwtAuthenticationFilter, GrpcAuthInterceptor
│   ├── exception/      typed exceptions, GlobalExceptionHandler (REST), GrpcErrors (gRPC)
│   ├── config/         AsyncConfig (thread pool), OpenApiConfig (Swagger)
│   └── resources/db/migration (schema, users, version columns)   resources/db/seed (demo data)
└── client/   JavaFX client (org.example.ishtirak.client), ONE PACKAGE PER LAYER (MVC)
    ├── resources/.../view   the views: FXML files + ishtirak.css
    ├── controller/     FXML controllers: UI events only
    ├── service/        what the screens need (one service per feature) + presentation logic
    ├── model/          view-models (ReadingRow, ReadingSheet, BillingPreview, AppStatus, ...)
    ├── api/            the client layer: ApiClient (REST + JSON), GrpcClient (gRPC), ApiException
    ├── component/      reusable UI: custom controls, table cells, dialogs, form validation
    ├── concurrent/     Tasks (background calls), ErrorHandler
    ├── navigation/     SceneManager (router) and the View enum
    ├── session/        SessionContext (logged-in user, JWT)
    └── util/           Format, Printing
```

Every feature of the server follows the same layering, and a layer only talks to the one below it:

```
REST controller ─┐
                 ├─> service (business rules, @Transactional) ─> repository ─> PostgreSQL
gRPC service ────┘
```

Controllers and gRPC services only translate requests and answers. Repositories are used by services only.
JPA entities never leave the server: every answer is a DTO record built by a mapper.

## 2. Technologies and third-party libraries

| Area | Technology / library | Version | Used for |
|---|---|---|---|
| Language | Java | 17 | all modules |
| Build | Maven (+ Maven Wrapper `mvnw`) | 3.8+ | multi-module build |
| Server | Spring Boot (`spring-boot-starter-web`) | 4.1.1 | REST controllers, embedded Tomcat, JSON |
| Server | Spring Data JPA + Hibernate | via Spring Boot | entities, repositories, `@Version` optimistic locking |
| Server | Spring Boot Validation (Hibernate Validator) | via Spring Boot | `@Valid`, `@NotBlank`, `@Positive`, ... on request DTOs |
| Server | Flyway (`spring-boot-starter-flyway`) | via Spring Boot | versioned schema migrations |
| Server | Spring Security (`spring-boot-starter-security`) | via Spring Boot | stateless filter chain, `@PreAuthorize`, BCrypt |
| Server | JJWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) | 0.13.0 | creating and verifying the JSON Web Tokens |
| Server | Spring gRPC (`spring-boot-starter-grpc-server`), grpc-java | 1.83.1 | gRPC server on its own port (Netty) |
| Server | springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | 3.2.1 | OpenAPI document and Swagger UI |
| Server | Spring for Apache Kafka (`spring-boot-starter-kafka`), `spring-kafka-test` | via Spring Boot (4.1.1) | publishing and consuming the domain events; embedded broker for the test |
| Server | PostgreSQL JDBC driver, HikariCP | via Spring Boot | database connection pool |
| Server | Lombok | via Spring Boot | `@Getter` / `@Setter` on entities |
| Database | PostgreSQL | 14+ (tested on 18) | persistent storage |
| Common | Protocol Buffers (`protobuf-java`), `grpc-protobuf`, `grpc-stub` | 4.35.1 / 1.83.1 | gRPC messages and stubs |
| Common | protobuf Maven plugin (`io.github.ascopes:protobuf-maven-plugin`) | 5.1.8 | generates the Java stubs from the `.proto` files (downloads `protoc` itself) |
| Common | Jakarta Validation API | 3.1.1 | validation annotations on the shared DTOs |
| Client | JavaFX (`javafx-controls`, `javafx-fxml`) | 21.0.6 | desktop UI, FXML views, `javafx.concurrent.Task` |
| Client | Jackson (`jackson-databind`, `jackson-datatype-jsr310`) | 2.21.2 | JSON for the REST calls |
| Client | Java `java.net.http.HttpClient` | JDK | REST calls |
| Client | `grpc-netty-shaded` | 1.83.1 | transport of the gRPC channel |
| Tests | JUnit 5, Mockito, Spring Boot Test | via Spring Boot | unit and integration tests |
| Tools | Docker Compose (`docker-compose.yml`) | — | starts Apache Kafka 4.2 for the optional events |
| Tools | IntelliJ IDEA, pgAdmin / psql, Git | — | development, database inspection, source control |

Apache Kafka is optional at run time: the application works without a broker (section 12).

## 3. Setup instructions

### 3.1 Requirements

* JDK 17 or newer. Do **not** keep a JDK copy inside the project folder.
* Maven 3.8+ (or use `./mvnw` / `mvnw.cmd`, no install needed). The first build needs internet access: Maven
  downloads the libraries and the protobuf plugin downloads the `protoc` compiler for your system.
* PostgreSQL 14+ running on `localhost:5432`

### 3.2 Create the databases (once)

```sql
-- in psql or pgAdmin, as the postgres user
CREATE DATABASE ishtirak_db;     -- used by the application
CREATE DATABASE ishtirak_test;   -- used by the automated tests (real PostgreSQL, not H2)
```

You do **not** create tables by hand: Flyway creates and migrates the schema at server start.

Settings, all optional (environment variables read by `application.properties`):

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ishtirak_db` | application database |
| `TEST_DB_URL` | `jdbc:postgresql://localhost:5432/ishtirak_test` | database of the tests |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | database account |
| `TOKEN_SECRET` | a development value | secret that signs the JWTs, **at least 32 characters** |
| `GRPC_PORT` | `9090` | port of the gRPC server |
| `KAFKA_ENABLED` | `false` | `true` publishes the domain events to Kafka and starts the audit consumer (section 12) |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | address of the Kafka broker |

### 3.3 Build and run

```bash
mvn clean install -DskipTests              # builds common (generates the gRPC stubs), server, client
java -jar server/target/server-1.0-SNAPSHOT.jar
# wait for "Started IshtirakApplication", then in a second terminal:
cd client && mvn javafx:run
```

In IntelliJ: open the root `pom.xml`, build once with Maven (`install`) so the gRPC classes are generated,
run `IshtirakApplication` (server), then run the client with the Maven goal `javafx:run` in the `client` module.

The server listens on two ports: **8080** for the REST API and **9090** for gRPC. The client uses
`localhost` for both; to reach another machine start it with
`-Dishtirak.api.url=http://host:8080 -Dishtirak.grpc.host=host -Dishtirak.grpc.port=9090`.

Once the server runs, the REST API documentation is at <http://localhost:8080/swagger-ui.html>.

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

The schema is created by Flyway from the versioned SQL files in `server/src/main/resources/db/migration`:

| Migration | Content |
|---|---|
| `V1__create_schema.sql` | the eight tables with their keys, constraints, indexes and the receipt sequence |
| `V2__seed_users.sql` | the three accounts of section 3.4 |
| `V3__add_version_columns.sql` | final project: a `version` column on every table whose rows are updated (optimistic locking) |
| `V4__create_audit_event.sql` | final project: the `audit_event` table filled by the Kafka consumer |
| `db/seed/V100`, `V101` | demo data, development database only |

Hibernate only *validates* that the entities match the schema (`spring.jpa.hibernate.ddl-auto=validate`).
The integrity rules live in the database itself, not only in Java: the server maps a violated constraint to a
409 error, so a rule holds even when two requests race past the checks of the service.

### 4.1 ER diagram

```mermaid
erDiagram
    ZONE ||--o{ SUBSCRIBER : "has"
    SUBSCRIBER ||--o{ SUBSCRIPTION : "owns meters"
    SUBSCRIPTION ||--o{ METER_READING : "is read monthly"
    METER_READING ||--o{ INVOICE : "is billed by"
    INVOICE ||--o{ PAYMENT : "is paid by"
    APP_USER ||--o{ METER_READING : "read_by"
    APP_USER ||--o{ PAYMENT : "received_by"
    TARIFF_MONTH }o..o{ METER_READING : "same billing_month (no FK)"

    APP_USER {
        serial user_id PK
        varchar username UK
        varchar password_hash "BCrypt only"
        varchar full_name
        varchar role "ADMIN or COLLECTOR"
        boolean active
        bigint version
    }
    ZONE {
        serial zone_id PK
        varchar name UK
        boolean is_rural
        bigint version
    }
    SUBSCRIBER {
        serial subscriber_id PK
        int zone_id FK
        varchar full_name
        varchar phone UK
        varchar address
        varchar status "ACTIVE or CLOSED"
        timestamp created_at
        bigint version
    }
    SUBSCRIPTION {
        serial subscription_id PK
        int subscriber_id FK
        varchar meter_serial UK
        smallint amperage "5 to 60, multiple of 5"
        numeric initial_reading
        date start_date
        date end_date "null while active"
        bigint version
    }
    TARIFF_MONTH {
        serial tariff_id PK
        date billing_month UK "first day of the month"
        numeric price_per_kwh
        numeric fee_5a
        numeric fee_10a
        numeric fee_per_extra_5a
        numeric rural_uplift_pct
        bigint version
    }
    METER_READING {
        serial reading_id PK
        int subscription_id FK
        date billing_month "unique with subscription_id"
        numeric reading_value
        timestamp read_at
        int read_by FK
        bigint version
    }
    INVOICE {
        serial invoice_id PK
        int reading_id FK "unique while not voided"
        numeric consumption_kwh "snapshot"
        numeric amount_due "snapshot"
        timestamp issued_at
        boolean voided
        varchar void_reason
        bigint version
    }
    PAYMENT {
        serial payment_id PK
        int invoice_id FK
        varchar receipt_no UK
        numeric amount
        varchar method "CASH or TRANSFER"
        timestamp paid_at
        int received_by FK
    }
```

`tariff_month` and `meter_reading` are joined on `billing_month` on purpose without a foreign key, because
readings may be entered before the ministry publishes the tariff of the month.

A ninth table, `audit_event`, stands apart from this model: it is the audit trail written by the Kafka
consumer (section 12). Its only link is `actor_id` → `app_user`.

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

Final project: every table except `payment` also has `version BIGINT NOT NULL DEFAULT 0` with a check
`version >= 0`. It is the optimistic-locking counter of Hibernate's `@Version` (section 7.3). Payments are
never updated, so they need none.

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

## 5. REST API

Base URL `http://localhost:8080`. All bodies are JSON; months are written `yyyy-MM` (e.g. `2026-11`), dates
`yyyy-MM-dd`. There are **33 REST endpoints**.

### 5.1 Swagger / OpenAPI

The API is documented with **springdoc-openapi**:

* Swagger UI: <http://localhost:8080/swagger-ui.html>
* OpenAPI document (JSON): <http://localhost:8080/v3/api-docs>

Every controller has a `@Tag` and every endpoint an `@Operation` with a summary, its roles and its error
codes; the request and response schemas come from the DTO records and their validation annotations. To try
a protected endpoint in the UI: run `POST /api/auth/login`, copy the `token` of the answer, click
**Authorize** and paste it.

### 5.2 Authentication and roles

1. `POST /api/auth/login` with `{"username":"admin","password":"admin123"}` returns
   `{"token":"<JWT>","role":"ADMIN","fullName":"Operator Admin","userId":1,"username":"admin"}`.
2. Every other call sends the token in a header: `Authorization: Bearer <token>`.
   A missing or bad token gives **401**; a collector calling an admin-only service gives **403 FORBIDDEN**.

See section 8 for how this is implemented.

*Deliberate change from the proposal:* the proposal lists zones as admin-only. `GET /api/zones` is open to
collectors because the Monthly readings screen (which collectors use) needs a zone selector and the Subscribers
list needs a zone filter. Creating, renaming and deleting zones remain admin-only.

### 5.3 Error format

Every error, from any endpoint, has the same shape (built by `GlobalExceptionHandler`, and by `SecurityErrors` for the security filter chain):

```json
{"status":409,"code":"DUPLICATE_PHONE","message":"Another subscriber already uses phone 70 999 111",
 "fieldErrors":[],"timestamp":"2026-11-02T20:43:10.58"}
```

| Status | Meaning |
|---|---|
| 400 `VALIDATION_ERROR` | Bean Validation failed; `fieldErrors` lists `{field, message}` pairs |
| 401 `INVALID_CREDENTIALS` / `UNAUTHORIZED` / `INVALID_TOKEN` / `TOKEN_EXPIRED` | wrong login; no token; bad token; expired token |
| 403 `ACCOUNT_DISABLED` / `FORBIDDEN` | disabled account, or the role may not call this service |
| 404 `NOT_FOUND` / `TARIFF_NOT_FOUND` | unknown id, or no tariff for the month |
| 409 *specific code* | business rule refused the request (codes listed per endpoint below, e.g. `DUPLICATE_PHONE`, `OVERPAYMENT`, `DUPLICATE_USERNAME`, `OWN_ACCOUNT`) |
| 500 `INTERNAL_ERROR` | unexpected failure; generic message, details only in the server log |

Success codes: **200** read or update, **201** create, **204** delete.


### 5.4 Endpoint reference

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
| `POST /api/readings/batch` | all | `{month, entries:[{subscriptionId, value}]}` | 200 `{saved, rejected:[{subscriptionId, code, message}], warnings:[...]}` | 400 (month missing or in the future, an entry null or without `subscriptionId`). Per row: `VALIDATION_ERROR` (value missing, negative or more than one decimal), `NOT_FOUND`, `INACTIVE`, `READING_BELOW_PREVIOUS`, `READING_LOCKED`; warning `HIGH_CONSUMPTION` (> 3× the 3-month average). Valid rows are saved even if others are rejected |
| `POST /api/billing/runs` | admin | `{month}` | 200 `{month, created, skipped, missingReadings:[...], totalBilled}` | 400, 404 `TARIFF_NOT_FOUND`. One transaction; running it again skips readings already invoiced |
| `GET /api/invoices?month&subscriberId&status` | all | query parameters, all optional; status `UNPAID`/`PARTIAL`/`PAID`/`VOID` | 200 `[{id, subscriberId, subscriber, zone, month, meterSerial, kwh, amountDue, paid, balance, status, issuedAt, voidReason}]` | 400, 404 (subscriber) |
| `GET /api/invoices/{id}/payments` | all | — | 200 `[{paymentId, invoiceId, receiptNo, amount, method, paidAt, receivedBy}]` | 404 |
| `POST /api/invoices/{id}/void` | admin | `{reason}` | 200 invoice | 400, 404, 409 `INVOICE_HAS_PAYMENTS` / `INVOICE_VOID` |
| `POST /api/invoices/{id}/payments` | all | `{amount, method}` (`CASH` or `TRANSFER`) | 201 `{paymentId, receiptNo, newBalance}` | 400, 404, 409 `INVOICE_VOID` / `OVERPAYMENT`. The invoice row is locked (`SELECT … FOR UPDATE`) to stop double payment |
| `GET /api/reports/dashboard?month` | admin | month required | 200 `{month, billed, collected, outstanding, collectionRate, missingReadings, zones:[{zoneId, zone, billed, collected}]}` | 400 |
| `GET /api/reports/arrears?zoneId` | admin | zoneId optional | 200 `[{subscriberId, subscriber, phone, zone, unpaidInvoices, balance}]`, largest balance first | 404 (zone) |
| `GET /api/audit?type&page&size` | admin | all optional; type `PAYMENT_RECORDED`/`INVOICE_VOIDED`/`BILLING_RUN_COMPLETED` | 200 `{content:[{id, type, actor, occurredAt, receivedAt, data}], page, size, totalElements, totalPages}`, newest first | 400 (unknown type). Filled by the Kafka audit consumer (section 12) |
| `GET /api/reports/cashup?date` | admin | date required, `yyyy-MM-dd` | 200 `{date, cash, transfer, total, payments, collectors:[{userId, collector, cash, transfer, total, payments, firstReceipt, lastReceipt}]}` | 400 (date missing or badly formatted) |

Final project additions to the errors above: `POST /api/billing/runs` answers 409 `BILLING_IN_PROGRESS` while
another run of the same month is executing, and any update answers 409 `CONCURRENT_UPDATE` when the row was
changed by someone else in the meantime (optimistic locking).

### 5.5 Billing formula

Implemented once, in `server/.../billing/BillingCalculator.java`:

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


### 5.6 Trying the API by hand

```bash
TOKEN=$(curl -s -H "Content-Type: application/json" -X POST localhost:8080/api/auth/login \
  -d '{"username":"admin","password":"admin123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/zones
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/api/reports/dashboard?month=2026-10"
```


## 6. gRPC services

About 20% of the endpoints of the server are gRPC: **8 RPCs next to the 33 REST endpoints (8 of 41)**. They
are the read-only lists and reports that the client loads all the time, and the billing run, whose progress is
streamed. The gRPC server listens on port 9090.

### 6.1 The .proto files

The services are defined in `common/src/main/proto/ishtirak/v1/`, one file per feature:
[`report.proto`](common/src/main/proto/ishtirak/v1/report.proto),
[`billing.proto`](common/src/main/proto/ishtirak/v1/billing.proto),
[`zone.proto`](common/src/main/proto/ishtirak/v1/zone.proto),
[`tariff.proto`](common/src/main/proto/ishtirak/v1/tariff.proto),
[`payment.proto`](common/src/main/proto/ishtirak/v1/payment.proto),
[`user.proto`](common/src/main/proto/ishtirak/v1/user.proto).
The **protobuf Maven plugin** runs `protoc` and the `protoc-gen-grpc-java` plugin in the `generate-sources`
phase of the `common` module; the generated messages and stubs (`common/target/generated-sources/protobuf`)
are compiled into the common jar, so the server and the client always use the same contract.

Conventions of the messages: money and other decimals travel as decimal strings (`"1250000"`, `"10.5"`) so
no precision is lost; months are `yyyy-MM`, dates `yyyy-MM-dd`.

### 6.2 Description of every RPC

| Service.RPC | Kind | Role | Request → response | Errors |
|---|---|---|---|---|
| `ReportService.GetDashboard` | unary | admin | `{month}` → billed, collected, outstanding, collection rate, missing readings and the amounts per zone | `INVALID_ARGUMENT` (month not `yyyy-MM`) |
| `ReportService.GetArrears` | unary | admin | `{zone_id?}` → subscribers who still owe money, largest balance first | `NOT_FOUND` (unknown zone) |
| `ReportService.GetCashup` | unary | admin | `{date}` → cash and transfer totals of the day, in total and per collector, with receipt ranges | `INVALID_ARGUMENT` (date not `yyyy-MM-dd`) |
| `BillingService.RunBilling` | **server streaming** | admin | `{month}` → a stream of `BillingProgress` messages: one per subscription handled (`processed`, `total`, `subscriber`), then a last message carrying the `summary` (invoices created and skipped, total billed, meters without a reading) | `INVALID_ARGUMENT`, `NOT_FOUND` (`TARIFF_NOT_FOUND`), `FAILED_PRECONDITION` (`BILLING_IN_PROGRESS`) |
| `ZoneService.ListZones` | unary | all | `{}` → all zones with their subscriber counts | — |
| `TariffService.ListTariffs` | unary | admin | `{}` → all monthly tariffs, newest first, each flagged `locked` when its month is invoiced | — |
| `PaymentService.ListPayments` | unary | all | `{invoice_id}` → the payments recorded on the invoice | `NOT_FOUND` (unknown invoice) |
| `UserService.ListUsers` | unary | admin | `{}` → all user accounts (no password hash) | — |

Every RPC can also fail with `UNAUTHENTICATED` (no token, bad or expired token) and, for an admin RPC called
by a collector or for a disabled account, `PERMISSION_DENIED`.

**The streaming RPC.** `RunBilling` reports the progress of a long-running job. The invoices are created in
one transaction; a progress message is sent before each subscription is handled, and the summary is sent
after the commit. If the client cancels the call (the Cancel button of the Billing run screen), the server
notices it at the next subscription, aborts and rolls the whole run back: no invoice is created.

### 6.3 Same service layer, no duplicated logic

A gRPC service is the twin of a REST controller: `ReportGrpcService` and `ReportController` both call
`ReportService`, `BillingGrpcService` and `BillingController` both call `BillingService.generateInvoices`,
and so on. The gRPC classes contain only the conversion between protobuf messages and the DTO records.
`GrpcIntegrationTest` proves it: data created over REST is read over gRPC, and an invoice created by the
gRPC billing run is skipped by a second run made over REST.

Errors use proper gRPC status codes (`GrpcErrors`, the gRPC twin of `GlobalExceptionHandler`):

| Service-layer error | HTTP (REST) | gRPC status |
|---|---|---|
| validation | 400 | `INVALID_ARGUMENT` |
| no / bad / expired token | 401 | `UNAUTHENTICATED` |
| wrong role, disabled account | 403 | `PERMISSION_DENIED` |
| unknown record | 404 | `NOT_FOUND` |
| business rule | 409 | `FAILED_PRECONDITION` |
| optimistic lock | 409 | `ABORTED` |
| anything unexpected | 500 | `INTERNAL` (generic message) |

The application's own error code (`TARIFF_NOT_FOUND`, `FORBIDDEN`, ...) travels in the `error-code` trailer
and field errors in `field-error` trailers.

### 6.4 The JavaFX client consumes gRPC

`GrpcClient` (package `client.api`) is the only class that opens a channel and uses the stubs. The screens
use it, through the services, for all eight RPCs: the Dashboard, Arrears and Daily cash-up reports, the zone
selectors, the Tariffs and Users lists, the payment history of an invoice, and the Billing run, where every
message of the stream moves a progress bar. It sends the JWT in the call metadata, sets a deadline on every
call (30 s, 10 min for the stream) and converts a `StatusRuntimeException` into the same `ApiException` as a
REST error, so the screens handle both the same way.

## 7. Architecture, threading and concurrency

### 7.1 Architecture diagram

```mermaid
flowchart TB
    subgraph CLIENT["JavaFX client"]
        direction TB
        V["View: FXML + CSS"] --> C["Controller: UI events only"]
        C --> S["Service + view-models: state and presentation logic"]
        S --> A["Client layer: ApiClient (REST), GrpcClient (gRPC)"]
        C -. "Tasks.run / runWithProgress" .-> P(["api-call pool: 4 daemon threads, javafx.concurrent.Task"])
        P -. "Task callbacks on the JavaFX Application Thread" .-> C
        NAV["SceneManager (router), SessionContext (user + JWT), AppStatus"] --- C
    end

    A -- "HTTP + JSON, Authorization: Bearer JWT (port 8080)" --> F
    A -- "gRPC, JWT in call metadata (port 9090)" --> G

    subgraph SERVER["Spring Boot server"]
        direction TB
        F["Spring Security filter chain: JwtAuthenticationFilter"] --> RC["REST controllers (@PreAuthorize, @Valid)"]
        G["GrpcAuthInterceptor"] --> GS["gRPC services (@PreAuthorize)"]
        RC --> SV["Services: business rules, @Transactional"]
        GS --> SV
        SV --> R["Repositories (Spring Data JPA)"]
        SV -. "CompletableFuture" .-> RP(["report pool: ThreadPoolTaskExecutor 4 to 6 threads"])
        RP -.-> R
        EX["GlobalExceptionHandler (REST) / GrpcErrors (gRPC)"] --- SV
    end

    R -- "HikariCP, 10 connections" --> DB[("PostgreSQL: constraints, row locks, version columns; schema by Flyway")]
```

Threads: on the server, Tomcat's request threads serve REST and the gRPC executor serves the RPCs; both call
the same services. On the client there is one JavaFX Application Thread for the UI and a small pool for
everything that waits for the network.

### 7.2 The client never blocks the JavaFX Application Thread

* Every REST or gRPC call goes through `Tasks.run(work, onSuccess, form, controlsToDisable...)`. The blocking
  call is wrapped in a `javafx.concurrent.Task` and executed by a fixed **ExecutorService of 4 daemon
  threads** (`api-call-N`). The UI is only touched in the Task's `onSucceeded` / `onFailed` / `onCancelled`
  callbacks, which JavaFX runs on the Application Thread.
* **Pool size.** The calls are I/O bound (the thread only waits for the server) and a screen starts at most
  two or three of them at once, so four threads never make the user wait; the fixed size also caps the
  connections one client opens. The threads are daemons, so a call that is still waiting cannot keep the
  application alive after its window is closed.
* **Progress.** While a call runs, the buttons that started it are disabled and the loading indicator of the
  main window is shown (`AppStatus.busyProperty`). The billing run uses `Tasks.runWithProgress`: the gRPC
  stream calls `Task.updateProgress` / `updateMessage`, and a `ProgressBar` and a `Label` are bound to the task.
* **Cancellation.** The Billing run screen has a **Cancel** button: `task.cancel()` interrupts the pool
  thread, which cancels the gRPC call; the server then rolls the run back.

### 7.3 Concurrency on the server

**Concurrent feature: the dashboard runs its queries in parallel.** `ReportService.dashboard` needs two
independent queries (amounts per zone, count of missing readings). Each one is started with
`CompletableFuture.supplyAsync(query, reportExecutor)` and the results are joined with `thenCombine`, so the
answer takes as long as the slower query instead of the sum of both. `ReportServiceTest` proves that they
really overlap on two `report-N` threads.

**Thread-pool sizing** (`AsyncConfig.reportExecutor`, a `ThreadPoolTaskExecutor`). The tasks are SQL queries,
so the limit is database connections (HikariCP gives 10), not CPU cores:

| Setting | Value | Reason |
|---|---|---|
| core size | 4 | two dashboards can load at the same time (two queries each) without queueing |
| max size | 6 | under load the pool never takes more than 6 of the 10 connections, so request threads always find one |
| queue | 50 | short bursts wait their turn instead of creating threads |
| rejection | `CallerRunsPolicy` | if even the queue is full, the request thread runs the query itself: slower, never an error |

**Race conditions prevented**

| Race | What would go wrong | How it is prevented |
|---|---|---|
| Two cashiers record a payment on the same invoice at the same time | together they collect more than the balance | `PaymentService` reads the invoice with a pessimistic row lock (`SELECT ... FOR UPDATE`): the second payment waits, then sees the new balance and gets 409 `OVERPAYMENT`. Tested with two threads in `PaymentIntegrationTest` |
| Two administrators start the billing run of the same month | duplicate invoices | (1) `BillingService.runningMonths`, a **thread-safe set** (`ConcurrentHashMap.newKeySet()`) shared by the REST and gRPC threads: `add()` checks and inserts atomically, the second run gets 409 `BILLING_IN_PROGRESS` at once (`BillingConcurrencyIntegrationTest`); (2) a row lock on the month's tariff covers several server instances; (3) the partial unique index allows one non-void invoice per reading whatever happens |
| Two users edit the same record (zone, subscriber, meter, tariff, user, reading, invoice) | the second save silently overwrites the first one (**lost update**) | **optimistic locking**: `@Version` on the entities and the `version` columns of migration V3. Hibernate adds `AND version = ?` to the UPDATE; the stale one fails and the client gets 409 `CONCURRENT_UPDATE` (`OptimisticLockingIntegrationTest`) |
| Two requests insert the same phone, meter serial, username, zone name or month | duplicates slip between the service's check and its insert | UNIQUE constraints in the database; `GlobalExceptionHandler` maps the violated constraint to the same 409 code as the service check |
| Receipt numbers under concurrent payments | the same number twice | a database sequence (`receipt_no_seq`), never "max + 1" |
| gRPC worker threads are pooled | a thread keeps the identity of the previous caller | `GrpcAuthInterceptor` sets the security context around every step of a call and clears it afterwards |

## 8. Security, validation and error handling

**Security (Spring Security + JWT).**

* **Stateless authentication.** `POST /api/auth/login` checks the BCrypt hash and returns a JWT signed with
  HMAC-SHA256 (`JwtService`, JJWT). The token carries the user id, username, role and expiry (12 hours). No
  HTTP session exists (`SessionCreationPolicy.STATELESS`, no cookie, CSRF disabled for that reason).
* **REST.** `JwtAuthenticationFilter` (a `OncePerRequestFilter` in the Spring Security filter chain) reads
  `Authorization: Bearer <token>`, verifies it and puts the caller in the security context. The account is
  read again on every request, so disabling a user or changing a role takes effect at once.
* **gRPC.** The client sends the same JWT in the call metadata (`authorization: Bearer <token>`).
  `GrpcAuthInterceptor`, a **server interceptor** applied to every service, verifies it before the service
  method runs and sets the same security context.
* **Role-based authorization.** `@PreAuthorize("hasRole('ADMIN')")` on the controller methods and on the
  gRPC services (`@EnableMethodSecurity`). For REST the same rules are also URL rules in `SecurityConfig`,
  so a collector is refused before the body of the request is even read.
* **Passwords.** BCrypt only (`PasswordEncoder` bean); the database refuses anything else with a CHECK
  constraint; a password hash is never sent to a client.

**Validation.**

* Server: Bean Validation on the request DTOs (`@NotBlank`, `@Size`, `@Pattern`, `@Positive`, `@Digits`,
  `@DecimalMin`, `@NotNull`) with `@Valid` on every `@RequestBody`. The rows of a reading batch are checked
  one by one in the service on purpose, so one bad row does not block the others.
* Client: every form is validated **before** anything is sent (`FormValidator`, same rules as the DTOs) and
  the message appears under the field. The server validates again; its field errors are shown the same way.

**Error handling.**

* REST: `GlobalExceptionHandler` (`@RestControllerAdvice`) gives every error the same body (section 5.3);
  errors of the security filter chain use the same body (`SecurityErrors`). Unexpected errors answer a
  generic 500 and are only detailed in the server log.
* gRPC: `GrpcErrors` returns proper status codes (section 6.3).
* Client: `ErrorHandler` is the one place where a failed call becomes a message. The user never sees a stack
  trace. A **timeout** (5 s to connect, 30 s per request, gRPC deadlines) or an **unreachable server** shows
  a banner with a Retry button that repeats the calls of the screen; an **expired session** (401) returns to
  the login screen with an explanation; a refused business rule (409) is explained in plain language.

## 9. Using the client (frontend)

### 9.1 How the client is built (MVC, separation of concerns)

| Layer | Package | Responsibility |
|---|---|---|
| View | `resources/.../view` | FXML files styled by one stylesheet (`ishtirak.css`) |
| Controller | `client.controller` | reacts to UI events, reads the inputs, shows the results. It builds no HTTP request, opens no channel and parses no JSON |
| Service and view-model | `client.service`, `client.model` | what a screen needs (`ZoneService`, `BillingService`, ...) and the presentation logic: which reading rows changed, the billing preview, the texts of the summaries, the state of the status area (`AppStatus`) |
| Client layer | `client.api` | `ApiClient` (REST: `HttpClient` + Jackson) and `GrpcClient` (gRPC stubs), the only classes that talk to the server |
| Navigation and session | `client.navigation`, `client.session` | `SceneManager` is the router (one `View` enum, one place that loads FXML); `SessionContext` holds the logged-in user and the JWT |

Reusable components (`client.component`):

| Component | Kind | Used by |
|---|---|---|
| `MonthPicker` | custom control (`ComboBox<YearMonth>`, used as `<MonthPicker/>` in FXML) | Dashboard, Readings, Billing run, Tariffs |
| `ZoneComboBox` | custom control with an optional "All zones" entry | Readings, Subscribers, Arrears |
| `FigureCell`, `Columns` | table cell for amounts (formatted, sorted by value) and column helpers | every table |
| `ReadingInputCell`, `ReadingTableRow` | editable table cell and self-colouring table row | Readings |
| `PasswordDialog`, `ReasonDialog`, `Dialogs` | dialogs that validate before closing; message and confirmation dialogs | Users, Subscriber details, everywhere |
| `FormValidator`, `FormErrors` | form validation before sending, and the messages under the fields | every form |

The interface resizes with the window (tables take the free space and stretch their columns), and every
screen has its three states: **loading** (indicator and disabled buttons), **empty** (a sentence in the empty
table, e.g. "No invoice yet.") and **error** (message under the field, dialog, or the connection banner).

### 9.2 Screens

Start the server first, then the client (section 3.3). After login, the main window shows a side menu on the
left and the selected screen in the centre. Menu items the user's role cannot use are hidden (a collector sees
Subscribers, Monthly readings, Payment counter and My password). **The billing month chosen on one screen is remembered and
reused by the others**, so you rarely have to pick it twice.

General behaviour on every screen:

* Server calls run in the background; a progress indicator spins and the action buttons are disabled meanwhile.
* A form is checked before it is sent; invalid input is shown in red under the matching field, whether the
  client or the server (400) found it.
* A refused action (409) opens an alert explaining the problem in plain language.
* If the session expires (401) you are sent back to the login screen.
* If the server is unreachable, a banner appears at the top with a **Retry** button.
* Destructive actions (close subscriber, void invoice, billing run) always ask for confirmation.

| Screen | Who | How to use it |
|---|---|---|
| **Login** | all | Type the username and password (see 3.4) and click **Log in**. **Clear** empties the form. |
| **Dashboard** | admin | Pick a month: the cards show *Billed*, *Collected*, *Outstanding*, *Collection rate* and *Meters without a reading*; the bar chart compares billed and collected per zone. **Refresh** reloads. |
| **Subscribers** | admin (collector: read only) | Search by name or phone and filter by zone/status; use **Previous/Next** to page. To add: click **New**, fill *Full name*, *Phone* (e.g. `03 123456`), *Address*, *Zone*, then **Save subscriber**. To edit: select a row, change the form, save. **Close subscriber** works only when the subscriber has no active meter and no balance. Double-click a row (or **Open details**) for the details screen. |
| **Subscriber details** | admin | Three tabs. *Profile*: contact data and balance. *Meters*: add a meter (**Add meter** with serial, amperage, initial reading, start date), change amperage (select it, edit, **Save changes**), or end it (*End date* + **End subscription**). *Invoices and payments*: all bills with paid and remaining amounts; select one to see its payments; **Send by WhatsApp** opens WhatsApp with a chat to the subscriber and the bill already typed (month, meter, consumption, amount, what is still to pay); **Print invoice** prints a copy for the subscriber; **Void invoice** asks for a reason (only for invoices without payments). **Back to subscribers** returns. |
| **Monthly readings** | all | Choose the month and the zone, click **Load zone**. Each meter shows its *Previous* reading; double-click the *Current* cell and type the new value (move between rows freely). Click **Save readings**: valid rows are saved, **red** rows were rejected (the *Check* column says why, e.g. below the previous reading), **amber** rows were saved but look unusually high. Invoiced readings are locked. |
| **Tariffs** | admin | The table lists every month's tariff. Click **New**, choose the month and enter *Price per kWh*, *Fee 5 A*, *Fee 10 A*, *Each extra 5 A* and *Rural uplift %* from the ministry's announcement, then **Save tariff**. Select a row to correct it; months that are already invoiced are shown as locked and cannot be edited. |
| **Billing run** | admin | Pick the month and click **Check readings** to list meters still missing a reading. Click **Generate invoices** and confirm: a progress bar follows the run subscription by subscription (gRPC stream) and **Cancel** stops it without creating any invoice. At the end a summary shows how many invoices were created or skipped and the total billed. Running it again for the same month never creates duplicates. |
| **Payment counter** | all | Type a subscriber's name or phone and click **Find**, select the subscriber, then select one of their open invoices. Enter the *Amount (LBP)* (partial payments allowed, up to the balance) and the *Method* (cash or transfer), click **Record payment**: the receipt number and new balance are shown. **Print receipt** then prints the receipt to hand to the subscriber. |
| **Arrears** | admin | Lists subscribers who still owe money, largest balance first, with their number of unpaid invoices. Filter by zone; **Refresh** reloads. |
| **Daily cash-up** | admin | Pick a day (today by default). The cards show the cash to hand over, the transfers, the total and the number of payments; the table gives one row per collector with their cash, transfers, payment count and receipt range. At the end of the day, compare each collector's cash with the money they hand over. **Print cash-up sheet** prints the report with a signature line per collector. |
| **Zones** | admin | Add a zone (**New**, *Name*, tick *rural* if the 10% uplift applies, **Save zone**), rename one (select, edit, save) or **Delete** it (refused while subscribers belong to it). |
| **Users** | admin | Lists every account. To add one: **New**, fill *Username*, *Full name*, *Role* and an *Initial password*, then **Save user**. Select a user to rename them, change their role or untick *Account enabled* to disable the account (the user is refused at once, even if logged in). **Reset password** opens a dialog that asks for the new password twice. Users are never deleted, so readings and payments keep their author. You cannot change your own role or disable yourself. |
| **Audit log** | admin | Lists who recorded which payment, voided which invoice or ran the billing, newest first, each as one sentence. Filter by kind of event; **Previous/Next** page through the trail; **Refresh** reloads. The lines are the domain events stored by the Kafka consumer, so the list only grows while the server runs with Kafka enabled (section 12). |
| **My password** | all | Type the current password, the new one twice, and click **Change password**. |

**Log out** at the bottom of the menu returns to the login screen.

**WhatsApp bills.** The button builds a `https://wa.me/<number>?text=<bill>` link and opens it with the default
application of the computer: WhatsApp Desktop when it is installed, otherwise WhatsApp Web in the browser.
Local numbers such as `03 123456` get the country code 961. Nothing is sent until the operator presses Send,
and no external service or account is involved.

**Printing.** Receipts, invoices and the cash-up sheet open the system printer dialog. On Windows, choose
*Microsoft Print to PDF* to save the document as a PDF file instead of printing it.

### 9.3 Suggested demo walkthrough

1. Log in as `admin` / `admin123`. Look at the Dashboard for September 2026 and the Arrears report.
2. Open Subscribers → a subscriber's details → *Invoices and payments* to see paid, partial and void bills.
3. Tariffs: the October 2026 tariff is still editable (not invoiced yet).
4. Billing run for October 2026: check readings, generate invoices and watch the progress bar, then run it again to show nothing is duplicated.
5. Log out, log in as `collector` / `collector123`: enter readings for November in Monthly readings, then take a
   partial payment at the Payment counter, note the receipt number and click **Print receipt**.
6. Log back in as `admin`: open **Daily cash-up** to see that payment under the collector's name, and print the sheet.
7. In **Users**, add a new collector, log in with it, then disable it from the admin session and show that it is
   refused immediately.


## 10. Tests

```bash
mvn test        # needs PostgreSQL running and the ishtirak_test database
```

**Unit tests (JUnit 5, Mockito, no database, no server)**

* `ReportServiceTest` (Mockito): the repositories are mocks. Checks the totals of the dashboard, that its two
  queries run in parallel on two `report-N` threads, that a failing query is reported as itself, and the
  arrears rules.
* `JwtServiceTest`: a token gives back its user; expired, tampered and foreign tokens are refused with the
  right code; a forged role breaks the signature; a secret that is too short is refused.
* `BillingCalculatorTest`: the formula alone: 5 A, 10 A, >10 A, rural, non-rural, first month, later month, rounding.
* `GlobalExceptionHandlerTest`: the shared error shape, the generic 500 answer, 409 for an optimistic lock.
* Client: `FormValidatorTest` (form validation rules), `ClientServiceTest` (reading grid, billing preview,
  filters, with stub clients), `GrpcClientTest` (against a scripted gRPC server: JWT metadata, the streamed
  call, cancellation by interrupt, status codes to `ApiException`, unreachable server), `JsonContractTest`,
  `FormatTest`, `PrintingTest`, `WhatsAppTest` (phone numbers in international form, the text of the bill, the link).

**Integration tests (the real server on random ports, real PostgreSQL `ishtirak_test`)**

* `*IntegrationTest`: real HTTP + JSON for every REST endpoint and documented error code, idempotent billing
  run, partial unique index, row lock on concurrent payments, billed − collected = outstanding, user
  management, daily cash-up.
* `AuthIntegrationTest`: login, 401 / 403 cases, the token is a JWT, an expired token gives `TOKEN_EXPIRED`,
  no session cookie is issued, a disabled account is refused at once.
* `GrpcIntegrationTest`: the eight RPCs with the generated stubs: JWT in the metadata, `UNAUTHENTICATED` and
  `PERMISSION_DENIED`, status codes of the service errors, the progress stream of the billing run, and the
  same data seen over REST and gRPC.
* `BillingConcurrencyIntegrationTest`: a second run of the same month is refused while the first is in progress.
* `OptimisticLockingIntegrationTest`: the second save of a stale copy is rejected (`@Version`).
* `KafkaEventsIntegrationTest`: against a real broker started inside the test (`@EmbeddedKafka`, no Docker
  needed): a payment, a voided invoice and a billing run made over REST are published after the commit and
  stored by the audit consumer; a refused action publishes nothing; an event delivered twice is stored once; `GET /api/audit` returns the
  trail newest first with its filter and paging, to the administrator only.

Each test starts from empty business tables, and the three seeded users are restored, so tests never depend on
each other.

## 11. Technical documentation (Javadoc)

Every class and every method of the three modules has a Javadoc comment: what it does, its parameters
(`@param`), what it returns (`@return`) and the exceptions it throws (`@throws`, with the HTTP status and
error code for the server's exceptions). To generate the HTML pages:

```bash
mvn javadoc:javadoc        # result: <module>/target/reports/apidocs/index.html for common, server and client
```

## 12. Apache Kafka: domain events and the audit consumer

The optional Kafka requirement. Three things that happen in the business are published as **domain events**
to Kafka topics with **Spring for Apache Kafka**, and a separate consumer stores them as an audit trail.

| Domain event | Topic | Published when | Data |
|---|---|---|---|
| `PAYMENT_RECORDED` | `ishtirak.payment-recorded` | a payment is recorded on an invoice | payment id, invoice id, receipt number, amount, method, new balance |
| `INVOICE_VOIDED` | `ishtirak.invoice-voided` | the administrator voids an invoice | invoice id, amount due, reason |
| `BILLING_RUN_COMPLETED` | `ishtirak.billing-run-completed` | a billing run commits (REST or gRPC) | month, invoices created and skipped, missing readings, total billed |

Every message is a `DomainEvent` in JSON: `{eventId, type, occurredAt, actorId, actor, data}`. The key of the
record is the event id.

### 12.1 Event flow

```mermaid
flowchart LR
    S["PaymentService / InvoiceService / BillingService<br/>(inside the @Transactional method)"]
      -- "DomainEvents.publish" --> A["Spring application event"]
    A -- "@TransactionalEventListener AFTER_COMMIT" --> P["KafkaEventPublisher (producer)<br/>KafkaTemplate.send"]
    P --> K[("Kafka topics<br/>ishtirak.payment-recorded<br/>ishtirak.invoice-voided<br/>ishtirak.billing-run-completed")]
    K -- "consumer group ishtirak-audit" --> C["AuditConsumer (@KafkaListener)<br/>on Kafka listener threads"]
    C --> AS["AuditService (@Transactional)"] --> DB[("audit_event table")]
```

* **Producer.** The services do not know Kafka: they call `DomainEvents.publish(type, data)` inside their
  transaction. `KafkaEventPublisher` listens with `@TransactionalEventListener(phase = AFTER_COMMIT)` and
  sends the event with `KafkaTemplate`, so a payment that is refused or rolled back never produces an event.
  The send is asynchronous; if the broker is down the failure is logged and the business action stays valid.
* **Consumer.** `AuditConsumer` is a separate consumer in its own group (`ishtirak-audit`). It only shares
  the topics with the producer, runs on Kafka's listener threads and persists each event through
  `AuditService` into the `audit_event` table (migration `V4`). The administrator reads the trail on the
  **Audit log** screen of the client (`GET /api/audit`). Kafka delivers at least once, so the
  consumer is idempotent: an event id that is already stored is ignored, and a UNIQUE constraint on
  `event_id` is the last guard.
* **Topics.** One topic per event type, declared in `KafkaConfig` and created at start-up when missing.

### 12.2 Running it

Kafka is **off by default**, so the application and its tests run without a broker. To turn it on:

```bash
docker compose up -d                 # starts Apache Kafka (KRaft, single node) on localhost:9092
# Linux / macOS
KAFKA_ENABLED=true java -jar server/target/server-1.0-SNAPSHOT.jar
# Windows PowerShell
$env:KAFKA_ENABLED = "true"; java -jar server/target/server-1.0-SNAPSHOT.jar
```

Then record a payment, void an invoice or run the billing in the client, and open **Audit log** in the menu:
the action is there. The server log also shows a line such as
`Audit: stored event 5e16... from ishtirak.payment-recorded (offset 0)`, and the audit trail is in the database:

```sql
SELECT occurred_at, event_type, actor, payload FROM audit_event ORDER BY audit_id DESC;
```

To watch the raw messages on a topic:

```bash
docker exec -it ishtirak-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic ishtirak.payment-recorded --from-beginning
```

`docker compose down` stops Kafka. The feature is tested without Docker by `KafkaEventsIntegrationTest`,
which starts an embedded broker.

## 13. What changed from the midterm to the final project

| Requirement | Midterm | Final project |
|---|---|---|
| Backend structure | packages by layer (`controller`, `service`, ...) | **package by feature**; DTOs grouped by feature too |
| Database | Flyway V1, V2 | V3 adds the `version` columns for optimistic locking |
| gRPC | — | 8 RPCs (20% of 41 endpoints), one server-streaming, same service layer, consumed by the client |
| Backend concurrency | row lock on payments | + parallel dashboard queries (`CompletableFuture` on a configured `ThreadPoolTaskExecutor`), thread-safe set against concurrent billing runs, `@Version` |
| Client threading | one new thread per call | shared `ExecutorService`, `Task` progress binding, cancellation |
| Client structure | one flat package | MVC layers: view, controller, service / view-model, client layer, components, navigation, session |
| Reusable components | `FormErrors` | custom controls, table cells, dialogs, `FormValidator` (section 9.1) |
| Security | hand-written HMAC token and interceptor | **Spring Security**, **JWT**, `@PreAuthorize`, gRPC server interceptor |
| Validation | server only | server + every client form before sending |
| API documentation | README table | + Swagger UI / OpenAPI (springdoc) |
| Tests | integration tests | + Mockito and other unit tests, gRPC and concurrency tests |
| WhatsApp bills | — | a bill is sent to the subscriber with one click from the details screen (`WhatsApp`, `InvoiceService.billMessage`) |
| Apache Kafka (bonus) | — | domain events published to Kafka, a separate audit consumer that persists them, `docker-compose.yml`, and an **Audit log** screen that shows the trail |

### Features added beyond the proposal (midterm)

Implemented for the midterm on top of the proposal's ten views and kept in the final project:

| Feature | Why it is useful | Server | Client |
|---|---|---|---|
| **User management** | The operator can hire or let go of collectors without editing the database: add accounts, change roles, disable access instantly, reset forgotten passwords. Every user can change their own password. | `UserController`, `UserService`, `UserMapper`; `POST /api/auth/password` in `AuthController`/`AuthService` | `users-view.fxml` + `UsersController`, `password-view.fxml` + `PasswordController` |
| **Daily cash-up** | At the end of the day the operator checks the cash each collector hands over against the receipts they issued. | `GET /api/reports/cashup` in `ReportController`/`ReportService`, aggregate query in `PaymentRepository` | `cashup-view.fxml` + `CashupController` |
| **Printing** | A paper receipt for the subscriber, a copy of an invoice when a bill is disputed, and a signed cash-up sheet. | — (uses existing data) | `Printing` (document content + JavaFX `PrinterJob`), buttons on Payment counter, Subscriber details and Daily cash-up |

