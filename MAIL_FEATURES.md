# Email Feature Guide

## Overview
This module adds transactional email capabilities to the Inzira Ticket System, including:
- Ticket delivery (PDF attachment) after successful payment
- Password reset initiation email
- Generic user notifications (extensible)

Provider-based sending allows choosing between SMTP and SendGrid, and a feature toggle safely disables email in environments without egress access.

## Providers and activation

- Master switch: `app.mail.enabled` (default: true). When false, emails are skipped using a no-op implementation; password reset links are logged for support.
- Provider selection: `app.mail.provider` = `smtp` | `sendgrid`.
  - `smtp` uses Spring's `JavaMailSender` with your SMTP server.
  - `sendgrid` uses SendGrid's HTTP v3 API (recommended on PaaS where SMTP egress is blocked, e.g., Render, Vercel, Fly.io).
- From address: `app.mail.from` is the sender used for all emails. It resolves from environment variables as follows: `MAIL_FROM` if set, otherwise `MAIL_USERNAME`, otherwise defaults to `no-reply@localhost`.

## Configuration Properties (`app.mail.*`)
| Property | Type | Default | Description |
|----------|------|---------|-------------|
| app.mail.enabled | boolean | true | Master switch. If `false`, a no-op implementation is used and emails are skipped (password reset links are logged). |
| app.mail.provider | enum | smtp | Provider to use: `smtp` or `sendgrid`. |
| app.mail.from | String | no-reply@localhost | Sender address used for all emails. Resolves from `MAIL_FROM` or fallback `MAIL_USERNAME`. |
| app.frontend.base-url | String | http://localhost:5173 | Base URL used to build password reset links. |
| app.mail.ticket-subject | String | Your Ticket | Base subject for ticket emails. Prefixed if `generic-subject-prefix` set. |
| app.mail.password-reset-subject | String | Password Reset | Subject for password reset emails. |
| app.mail.generic-subject-prefix | String | [Inzira] | Optional brand prefix added to all subjects. |
| app.mail.test.enabled | boolean | false | Gate to expose test-only endpoints under `/api/test/mail/**`. Enable temporarily only in non-production.

Add to `application.yml` (example):
```yaml
app:
  mail:
    enabled: true
    provider: sendgrid # or smtp
    from: "tickets@inzira.example"
    ticket-subject: "Your Inzira E-Ticket"
    password-reset-subject: "Reset Your Inzira Password"
    generic-subject-prefix: "[Inzira]"

spring:
  mail:
    host: smtp.mailprovider.com
    port: 587
    username: ${SMTP_USER}
    password: ${SMTP_PASS}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
```

Environment mapping used in `application.properties`:

- Global
  - `APP_MAIL_ENABLED` → `app.mail.enabled`
  - `APP_MAIL_PROVIDER` → `app.mail.provider` (smtp|sendgrid)
  - `MAIL_FROM` → `app.mail.from` (preferred) or fallback to `MAIL_USERNAME`
  - `FRONTEND_BASE_URL` → `app.frontend.base-url`
- SendGrid provider
  - `SENDGRID_API_KEY` → `app.mail.sendgrid.api-key`
- SMTP provider
  - `MAIL_HOST` → `spring.mail.host`
  - `MAIL_PORT` → `spring.mail.port`
  - `MAIL_USERNAME` → `spring.mail.username`
  - `MAIL_PASSWORD` → `spring.mail.password`
  - Optional advanced: `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS_ENABLE`, `MAIL_SMTP_STARTTLS_REQUIRED`, `MAIL_SMTP_CONNECTION_TIMEOUT`, `MAIL_SMTP_TIMEOUT`, `MAIL_SMTP_WRITE_TIMEOUT`, `MAIL_SMTP_SSL_TRUST`, `MAIL_SMTP_SSL_PROTOCOLS`

## Runtime Behavior
| Scenario | Implementation | Result |
|----------|----------------|--------|
| `app.mail.enabled=false` | `NoOpEmailService` | Calls are logged (including reset link), no network activity. |
| `app.mail.enabled=true` and `app.mail.provider=smtp` | `DefaultEmailService` | Sends via SMTP using Spring `JavaMailSender`. |
| `app.mail.enabled=true` and `app.mail.provider=sendgrid` | `SendGridEmailService` | Sends via SendGrid HTTP API; works on platforms that block SMTP. |

## Ticket Email Flow
1. Payment succeeds (`processCallback` for gateway or cash path)
2. Booking marked `CONFIRMED` and ticket PDF generated if missing
3. PDF bytes loaded (if present) and sent as attachment
4. Failures logged; do not block business flow

## Password Reset Flow
Implemented End-to-End (Phase 2):

| Step | Component | Description |
|------|-----------|-------------|
| 1 | `POST /api/auth/password/reset-request` | Accepts `{ "email": "user@example.com" }`. Always returns 200 with generic message to prevent user enumeration. Generates a `PasswordResetToken` (UUID) with 30‑minute TTL. Older tokens for same user may optionally remain (single-use enforced) – consider pruning in future. |
| 2 | Email Dispatch | Sends email containing link constructed as: `{app.frontend.base-url}/reset-password?token={token}`. |
| 3 | `GET /api/auth/password/validate?token=...` | Returns JSON describing token status: `{ "valid": true/false, "expired": true/false, "used": true/false }`. Frontend uses this to gate the form. |
| 4 | `POST /api/auth/password/reset` | Body: `{ "token": "..", "newPassword": ".." }`. Validates token (not expired, not used), encodes password, updates user, marks token used (single-use). |
| 5 | Expiry / Cleanup | `PasswordResetService.purgeExpiredTokens()` deletes expired tokens (can be scheduled). |

Token Lifetime: 30 minutes (configurable by adjusting service constant if needed – currently inline; externalize later if variability required).

Operational note: When email is disabled (`app.mail.enabled=false`), the backend logs the full reset link at INFO to aid support in test/staging environments.

### Frontend Integration
React pages:
* `ForgotPassword` → calls initiate endpoint, always shows success screen.
* `ResetPassword` → loads via email link, validates token automatically, presents reset form, and shows success or invalid/expired states.

### New Configuration Property
| Property | Purpose | Default |
|----------|---------|---------|
| `app.frontend.base-url` | Base URL used to build password reset links (environment specific) | `http://localhost:5173` |

Set this per environment (e.g. production: `https://app.inzira.example`). If not set, local default is safe for dev only. Always include scheme (https in production).

### Sample Requests / Responses
Initiate:
```
POST /api/auth/password/reset-request
{ "email": "user@example.com" }
→ 200 OK { "message": "If an account exists, password reset instructions have been sent." }
```

Validate:
```
GET /api/auth/password/validate?token=1b2c...
→ 200 OK { "valid": true, "expired": false, "used": false }
```

Complete:
```
POST /api/auth/password/reset
{ "token": "1b2c...", "newPassword": "Str0ng!Pass" }
→ 200 OK { "message": "Password reset successful" }
```

Error (expired token):
```
→ 400 { "message": "Token expired" }
```

### Validation & Error Handling
* Initiate is idempotent and non-enumerative.
* Validate distinguishes between `valid=false` vs `expired=true` vs `used=true` for better UX (frontend chooses messaging; backend avoids leaking existence at initiate stage only).
* Complete enforces single-use by marking `used=true` in same transactional boundary as password update.

### Security Notes (Applied)
* Tokens stored as plain UUID currently (acceptable for MVP). Recommend hashing (SHA-256 w/ random salt) before persistence for defense in depth.
* Link uses configurable base; production must be HTTPS.
* No timing side-channel on initiation (constant success path).
* Suggest adding simple rate limit (e.g. bucket4j filter) for `/reset-request` to mitigate abuse.

### Operational Considerations
* If emails fail, user experience still shows success (initiate) but no email arrives—support staff can manually trigger again; logs include a correlation where appropriate.
* Purge job can be scheduled (e.g., every hour) to keep table small if high volume.

### Future Enhancements
* Hash + salt token values (update service + validation logic).
* Configurable TTL via `app.security.password-reset.ttl-minutes`.
* Limit to latest N active tokens per user (delete older on creation).
* Notification audit trail (entity/table) for compliance.
* Optional reCAPTCHA / hCaptcha on initiate to reduce automated abuse.

## Extension Points
| Need | Approach |
|------|----------|
| HTML templating | Introduce Thymeleaf / FreeMarker and load templates from classpath. |
| Email queueing | Wrap send calls and enqueue to a message broker (e.g., RabbitMQ) for async dispatch. |
| Multi-language | Parameterize template selection by user locale. |
| Metrics | (Implemented separately) counters for success/failure per email type. |

## Failure Handling Philosophy
- Email operations are non-critical side-effects; exceptions are caught and logged.
- Primary transaction (payment/booking confirmation) must not roll back due to mail failure.

## Security Considerations
- Never include sensitive tokens directly without hashing/persisting with expiry.
- Use HTTPS links only.
- Avoid leaking internal IDs in links—use opaque, time-bound tokens.

## Testing Strategy
| Test Type | Description |
|----------|-------------|
| Unit | `DefaultEmailServiceTest` uses mocked `JavaMailSender` to assert sending logic. |
| No-Op | `NoOpEmailServiceTest` ensures methods are safe. |
| Integration (future) | End-to-end test with local SMTP trap (GreenMail / Testcontainers Mailhog). |

### Testing without UI (manual)

Enable test endpoints temporarily (non-production only): set `app.mail.test.enabled=true` (env: `APP_MAIL_TEST_ENABLED=true`). This exposes:

- `POST /api/test/mail/notification` to trigger a simple notification to a target email
- `POST /api/test/mail/password-reset` to trigger a password reset email for an existing user

Secure this behind environment gating only for short windows in staging/dev; do not enable in production.

## Operational Tips
- Use a dedicated SMTP credential with minimal scope.
- Monitor bounce & complaint metrics (future integration with provider API).
- Rotate credentials periodically.

## Platform guidance: Render (or similar PaaS)

Many PaaS providers block outbound SMTP. Use SendGrid provider:

1) Set environment variables in your service:
  - `APP_MAIL_ENABLED=true`
  - `APP_MAIL_PROVIDER=sendgrid`
  - `SENDGRID_API_KEY=...` (Render Secret)
  - `MAIL_FROM=noreply@yourdomain.com` (verified sender/domain in SendGrid)
  - `FRONTEND_BASE_URL=https://your-frontend.example`
2) Deploy, then verify delivery using a real flow (e.g., password reset) or temporarily enable `APP_MAIL_TEST_ENABLED=true` and call the test endpoints.
3) After validation, ensure test endpoints are disabled.

SMTP fallback (for local/dev only):
  - `APP_MAIL_ENABLED=true`
  - `APP_MAIL_PROVIDER=smtp`
  - `MAIL_HOST=smtp.gmail.com`
  - `MAIL_PORT=587`
  - `MAIL_USERNAME=your@gmail.com`
  - `MAIL_PASSWORD=your-app-password` (use Gmail App Password, not your login)
  - `MAIL_SMTP_STARTTLS_ENABLE=true`

## Troubleshooting
| Symptom | Cause | Mitigation |
|---------|-------|------------|
| `Binding to AppMailProperties failed (from must not be blank)` | Missing `app.mail.from` | Set a valid address or leave default. |
| Emails silently skipped | Feature disabled | Set `app.mail.enabled=true`. |
| Attachment missing | PDF generation failed | Check logs for `Ticket PDF generation failed`. |
| 401/403 from SendGrid API | Invalid API key or sender not verified | Rotate `SENDGRID_API_KEY`, verify domain/sender in SendGrid, set `MAIL_FROM` to a verified address. |
| SMTP timeouts on PaaS | Outbound SMTP blocked | Switch provider to SendGrid (`APP_MAIL_PROVIDER=sendgrid`). |

## Roadmap (Suggested)
- [x] Persist password reset tokens with expiry + consumption endpoint (DONE)
- [x] Provider-based sending (SMTP and SendGrid) with clean env mapping
- [ ] Add structured email event audit table
- [ ] Introduce template engine & localization
- [ ] Add async queue + retry
- [ ] Provider bounce/complaint webhook ingestion
- [ ] Token hashing & rate limiting for password reset

---
Generated: 2025-09-22
