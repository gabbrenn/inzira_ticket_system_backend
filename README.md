# Inzira Ticket System – Backend

Spring Boot backend for the Inzira multi‑role bus ticketing platform. Provides authentication, booking, schedules, agency management, payments, analytics, file uploads (logos, tickets), and admin reporting. Supports PostgreSQL, MySQL, or local H2 (default) with zero code changes.

## Contents
1. Features
2. Tech Stack
3. Architecture & Modules
4. Quick Start (H2)
5. Database (Postgres / MySQL)
6. Environment Variables (.env)
7. Scheduled Jobs
8. Analytics & Listings
9. File Uploads
10. Docker & Docker Compose
11. Distroless / Layered Images
12. Health & Actuator
13. Deployment (Render example)
14. Common Tasks
15. Contributing
16. License
17. Test Profile & Local Testing
18. Email & Password Reset

---
## 1. Features
Core:
### Automatic Seat Hold Expiry & Realtime Events

Unpaid PENDING bookings automatically expire after a configurable window (default 5 minutes). A scheduled task runs every minute and:

1. Finds bookings where status = `PENDING` and paymentStatus = `PENDING` older than the cutoff.
2. Restores the held seats back to the related schedule's `availableSeats`.
3. Deletes the stale booking record (removing the seat hold entirely).

Configuration:

```
booking.expiry.minutes=5
```

Add the above property to `application.properties` (or an environment-specific profile) to change the expiry window. Increasing the window increases the time seats remain locked for unpaid users; decreasing it improves seat turnover but may frustrate slow payers.

Implementation details:
* Service: `BookingExpiryService` (`@Scheduled(fixedRate = 60_000)`).
* Repository method: `findByStatusAndPaymentStatusAndCreatedAtBefore("PENDING","PENDING", cutoff)`.
* Transactional scope ensures seat restoration and booking deletion are atomic.
* Realtime push: On each expiry an SSE event `BOOKING_EXPIRED` is emitted via `BookingEventsPublisher` so connected clients can immediately remove the stale booking.

Safety considerations:
* Seat restoration adds `numberOfSeats` back to `Schedule.availableSeats` before deleting booking.
* If deletion fails mid-loop, subsequent runs will retry any remaining stale bookings.

Testing:
* `BookingExpiryServiceTest` covers seat restoration and no-op behavior.

Future enhancements:
* Persist an audit log entry on expiry.
* Grace period messaging to users (e.g., warning toast at < 30s).
* Additional event types (BOOKING_CONFIRMED, PAYMENT_FAILED) unified over the same SSE channel.
- CORS configurable via env / property

Admin & Analytics:
### Realtime Booking Events (SSE)

Endpoint:
```
GET /api/bookings/events (text/event-stream)
```

Security:
* Requires standard JWT authentication (send `Authorization: Bearer <token>` header).
* CORS restricted to configured origins (`app.cors.allowed-origins`).

Event format:
```
event: BOOKING_EXPIRED
data: {"bookingId":123,"type":"BOOKING_EXPIRED"}
```

Client logic (simplified JS):
```js
const es = new EventSource(apiBase + 'bookings/events', { withCredentials: true })
es.addEventListener('BOOKING_EXPIRED', e => {
  const payload = JSON.parse(e.data)
  removeBooking(payload.bookingId)
})
```

Timeout: Emitters are created with no server timeout; clients should reconnect on network loss. A lightweight heartbeat can be added later if needed.

- Metrics summary (bookings, payments, schedule stats)
- Time-series trends (daily / weekly) DB-agnostic
- Top agencies by bookings & revenue
- Bookings & Payments listings with filters & CSV export
- Grouped agency summaries

DevOps:
- Multi-DB support (hibernate infers driver)
- H2 fallback for local dev (no env required)
- Docker multi-stage build + distroless option
- Layered JAR for faster container rebuilds
- Actuator health endpoints (liveness/readiness)

## 2. Tech Stack
- Spring Boot 3.4.x (Web, Security, Data JPA, Validation, Scheduling, Actuator)
- Java 17 (Temurin)
- PostgreSQL / MySQL / H2
- JWT (jjwt)
- MapStruct, Lombok
- ZXing (QR), iText (PDF)
- Stripe SDK
- Maven

## 3. Architecture & Modules
Package overview (simplified):
```
com.inzira
  ├─ admin       (admin controllers: metrics, analytics, listings)
  ├─ agency      (agency operations)
  ├─ customer    (customer booking endpoints)
  ├─ shared      (entities, repositories, security, utils, scheduling)
  └─ InziraTicketSystemApplication
```

Scheduling: cleanup tasks run via `@EnableScheduling` for unpaid bookings.

## 4. Quick Start (H2 – No External DB)
```bash
mvn spring-boot:run
# App on http://localhost:8080
```
Defaults (from `application.properties`): H2 file DB `jdbc:h2:file:./data/inzira`.

## 5. Database Configuration
Set these environment variables (or `.env`) to switch DB:
PostgreSQL:
```
DB_URL=jdbc:postgresql://host:5432/dbname
DB_USERNAME=postgres
DB_PASSWORD=secret
```
MySQL:
```
DB_URL=jdbc:mysql://host:3306/dbname
DB_USERNAME=dbuser
DB_PASSWORD=secret
```
H2 (explicit):
```
DB_URL=jdbc:h2:file:./data/inzira;DB_CLOSE_DELAY=-1;MODE=PostgreSQL
DB_USERNAME=sa
DB_PASSWORD=
```
Hibernate dialect is auto-detected; no need to set manually.

## 6. Environment Variables (.env)
Sample provided in `.env.example`:
```
JWT_SECRET=change-me
app.cors.allowed-origins=http://localhost:5173
STRIPE_SECRET_KEY=sk_test_...
STRIPE_PUBLIC_KEY=pk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...
```
The `spring-dotenv` library loads `.env` automatically (dotenv.enabled=true).

## 7. Scheduled Jobs
- Unpaid Booking Cleanup: runs every minute; removes bookings older than 5 minutes with unpaid status and restores seats.

## 8. Analytics & Listings
Endpoints (prefix `/api/admin`):
- `/metrics/summary`
- `/analytics/bookings/trend/day|week`
- `/analytics/payments/trend/day|week`
- `/analytics/top/agencies/bookings|revenue`
- `/bookings` & `/payments` (filters: status, agencyId, start, end)
- `/bookings/export` & `/payments/export` (CSV)
- `/groups/agencies/summary`

All trend computations are DB-agnostic (Java time bucket iteration).

## 9. File Uploads
Stored under `uploads/` (logos, ticket PDFs). Mount as persistent volume in production. Response URLs typically served via static mapping (ensure resource handler or direct mapping in config).

## 10. Docker & Docker Compose
Build standard image:
```bash
docker build -t inzira-backend ./inzira_ticket_system_backend
docker run --rm -p 8080:8080 inzira-backend
```

Compose (Postgres profile):
```bash
docker compose --profile postgres up --build
```
Compose (MySQL profile):
```bash
docker compose --profile mysql up --build
```
Services:
- `backend` (Postgres) / `backend-mysql` (MySQL)
- `postgres`, `mysql`
Volumes: `pgdata`, `mysqldata`, `backend_uploads`

## 11. Distroless / Layered Images
- Default `Dockerfile` uses multi-stage + Spring Boot layertools.
- `Dockerfile.distroless` produces a smaller, minimal runtime (no shell, use for production). Example:
```bash
docker build -f inzira_ticket_system_backend/Dockerfile.distroless -t inzira-backend-distroless ./inzira_ticket_system_backend
```

## 12. Health & Actuator
Enabled endpoints:
```
/actuator/health
/actuator/info
```
You can uncomment HEALTHCHECK in `Dockerfile` once Actuator is verified. Add more exposure via:
```
management.endpoints.web.exposure.include=health,info,metrics
```

## 13. Deployment (Render Example)
1. Create new Web Service -> Select backend directory.
2. If using Docker: Render detects `Dockerfile`.
3. Set environment variables (DB_*, JWT_SECRET, Stripe keys, app.cors.allowed-origins).
4. Add Persistent Disk mounted at `/app/uploads`.
5. (Optional) Switch to distroless: rename or specify alt Dockerfile.
6. For health monitoring: enable healthcheck hitting `/actuator/health`.

## 14. Common Tasks
Create Admin (if no UI flow): implement or expose initial bootstrap endpoint (not included by default) or manually insert row.
Clear Local H2: delete `./data/inzira*` files.
CSV Exports: admin endpoints return `text/csv` with `Content-Disposition` header.
Switch DB quickly:
```bash
export DB_URL=jdbc:postgresql://localhost:5432/inzira
export DB_USERNAME=inzira
export DB_PASSWORD=secret
mvn spring-boot:run
```

## 15. Contributing
1. Fork & branch: `git checkout -b feature/xyz`
2. Write tests / keep layers small.
3. Run build: `mvn -DskipTests package` (or with tests).
4. Open PR with clear description.

Coding Guidelines:
- Prefer constructor injection
- Keep controllers thin; use services (where applicable)
- Avoid DB-specific SQL in repositories for portability
- Null-safe BigDecimal math for payment sums

## 16. License
Apache 2.0 (see root `LICENSE`).

## 17. Test Profile & Local Testing
The project ships with a dedicated `test` Spring profile consumed by unit tests to ensure fast, isolated, and side‑effect free execution.

File: `src/test/resources/application-test.properties`

Key properties:
```
spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1
spring.jpa.hibernate.ddl-auto=update
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.open-in-view=false
app.mail.enabled=false        # swaps real mail sender for NoOpEmailService
file.upload-dir=./target/test-uploads
```

Why:
* In‑memory H2 offers clean schema per test run (no leakage).
* Disables real email to avoid accidental external calls.
* Puts transient uploads under `target/` (safe to wipe with `mvn clean`).
* Keeps production / dev configs untouched while tests run.

Running all tests:
```
mvn test
```
Single test:
```
mvn -Dtest=PasswordResetServiceTest test
```
If you add a new component that requires a property, mirror it in this file; otherwise the Spring context test will fail with an unresolved placeholder.

## 18. Email & Password Reset
Email sending is feature‑toggled via `app.mail.enabled` and supports provider selection via `app.mail.provider` (`smtp` or `sendgrid`). See `MAIL_FEATURES.md` for full configuration, env mappings, and platform guidance.

### Beans
* `DefaultEmailService` (active when `app.mail.enabled=true` AND `app.mail.provider=smtp`) – builds and sends MIME messages via SMTP, attaches PDFs, records Micrometer counters.
* `SendGridEmailService` (active when `app.mail.enabled=true` AND `app.mail.provider=sendgrid`) – sends via SendGrid HTTP API (works on PaaS that block SMTP), supports PDF attachments.
* `NoOpEmailService` (active when `app.mail.enabled=false`) – logs intent only and, for password resets, logs the reset link for support in non‑prod.

### Metrics
Counter: `email.sent` with tags:
* `type` = `ticket` | `password_reset` | `notification`
* `outcome` = `success` | `failure`

Example query (Prometheus style):
```
sum by (type,outcome) (email_sent_total)
```

### Configuration (`AppMailProperties`)
```
app.mail.enabled=true
app.mail.provider=sendgrid # or smtp
app.mail.from=no-reply@example.com
app.mail.ticket-subject=Your Ticket
app.mail.password-reset-subject=Password Reset
app.mail.generic-subject-prefix=[Inzira]
```
Environment variables commonly used:
```
APP_MAIL_ENABLED=true
APP_MAIL_PROVIDER=sendgrid
SENDGRID_API_KEY=...
MAIL_FROM=noreply@yourdomain.com
FRONTEND_BASE_URL=https://your-frontend.example
```
For SMTP provider, set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and TLS options as needed. Refer to `MAIL_FEATURES.md` for details.

### Ticket Emails
Triggered after successful payment confirmation; includes PDF attachment `ticket-<bookingRef>.pdf` if available.

### Password Reset Flow
* Entity: `PasswordResetToken` (UUID token, 30‑minute TTL, used flag).
* Service: `PasswordResetService` (initiate -> validate -> consume -> purgeExpiredTokens).
* Consume logic sets `used=true` on the managed entity (avoids stale state issues from bulk JPQL updates).
* Purge removes expired rows with a single delete query.

Suggested production hardening:
* Hash token values before persisting (defense in depth if DB leaked).
* Limit concurrent active tokens per user (delete older on creation).
* Add rate limiting for initiation endpoint.
* Deliver reset link using the actual frontend base URL (configure via property, e.g. `app.frontend.base-url`).

#### Endpoints Summary
```
POST /api/auth/password/reset-request   # body: { "email": "user@example.com" }
GET  /api/auth/password/validate?token=UUID
POST /api/auth/password/reset           # body: { "token": "UUID", "newPassword": "Str0ngPass" }
```
Property controlling link base:
```
app.frontend.base-url=https://app.example.com
```
Frontend renders pages `/forgot-password` and `/reset-password?token=...` to complete flow. Initiation endpoint is non‑enumerative (always 200). Tokens single‑use (marked `used=true` when consumed) with 30‑minute TTL and periodic purge.

### Adding New Email Types
1. Extend `EmailService` interface.
2. Implement method in both `DefaultEmailService` and `NoOpEmailService`.
3. Add new tagged counters (follow existing pattern for visibility).

---
Built for scalable multi-agency ticketing.📍
