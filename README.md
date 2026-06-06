# LeadFix CRM

LeadFix CRM is a production-minded MVP for repair and service businesses. It helps a small shop track customers, repair orders, follow-ups, notes, activity history, and dashboard metrics from one clean web app.

The project is built as a modular monolith: one Spring Boot backend, one React frontend, one PostgreSQL database, and clear tenant boundaries for every business record.

## Product Overview

Repair shops often juggle customer messages, sticky notes, spreadsheets, missed callbacks, and unclear job status. LeadFix turns that workflow into a simple CRM:

- Capture a client.
- Create a repair lead.
- Move the job through statuses.
- Add notes and reminders.
- Review recent activity.
- Understand the shop pipeline from the dashboard.

## Business Problem

Small repair shops need operational software, but many CRM tools are too generic and many repair platforms are too heavy. LeadFix focuses on the core day-to-day loop: who needs help, what device is being repaired, what is the current status, who needs a callback, and what changed recently.

## Key Features

- JWT authentication with access tokens and HttpOnly refresh-token cookies.
- IP-based rate limiting for sensitive auth endpoints.
- Company-based multi-tenancy.
- Role-based permissions for owners, managers, and technicians.
- Owner-managed team users for managers and technicians.
- Clients CRUD with search and pagination.
- Repair leads CRUD with status updates and filters.
- Human-friendly client, lead, and employee assignment selectors in CRM forms, so staff do not type database IDs.
- CSV exports for filtered leads, clients, and reminders.
- Public repair status links for customer-facing read-only progress checks.
- File attachments for repair photos, receipts, and diagnostic documents.
- Kanban-style lead status workflow.
- Lead details with notes and activity timeline.
- Reminders for leads and clients, including overdue and due-today filters.
- Optional Telegram notifications for due reminders.
- Company-wide activity feed with human-readable context.
- Dashboard metrics for lead statuses, reminders, clients, and revenue, with completed revenue falling back to estimates when final prices are not confirmed.
- Responsive CRM layout for desktop, tablet, phone, and future Telegram Mini App testing.
- Docker Compose setup for PostgreSQL, backend, and frontend.
- Swagger/OpenAPI documentation for backend endpoints, enabled for local/demo and configurable for production.
- Telegram Bot API integration for reminder notifications, disabled by default.

## Tech Stack

- Backend: Java 21, Spring Boot 3, Spring Security, Spring Data JPA.
- Frontend: React 18, TypeScript, Vite.
- Database: PostgreSQL 16.
- Migrations: Flyway.
- Auth: JWT access tokens, HttpOnly refresh-token cookies, BCrypt password hashing.
- Deployment: Docker Compose, backend Dockerfile, frontend Nginx Dockerfile.
- API docs: Swagger/OpenAPI.

## Architecture

```text
Browser
  -> React + Vite frontend served by Nginx
  -> REST API
  -> Spring Boot modular monolith
  -> Spring Data JPA repositories
  -> PostgreSQL
  -> Flyway migrations
```

Backend modules:

- `auth`: registration, login, refresh tokens, current user.
- `user`: tenant user model, profile data, and owner-managed team users.
- `client`: client records and search.
- `lead`: repair orders, status transitions, filters.
- `attachment`: lead file metadata and local filesystem storage.
- `note`: lead notes.
- `activity`: activity timeline and enrichment.
- `reminder`: follow-ups and task status.
- `telegram`: config-based reminder notifications through Telegram Bot API.
- `dashboard`: aggregate metrics.
- `common`: security, responses, exceptions, validation, health, OpenAPI.

## Security Model

- Passwords are hashed with BCrypt.
- API authentication uses Bearer JWT access tokens.
- Refresh tokens are stored in HttpOnly cookies in the browser and hashed at rest in PostgreSQL.
- Refresh tokens rotate on every refresh.
- Reusing a previously rotated/revoked refresh token revokes the whole token family.
- Login and registration return an access token in JSON and set the refresh token cookie.
- Refresh reads the cookie, rotates the refresh token, returns a new access token, and sets a new cookie.
- Logout revokes the cookie token if present, clears the cookie, and clears frontend auth state.
- Login, registration, and refresh endpoints are rate-limited by client IP.
- Disabled users cannot log in.
- `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, and health endpoints are public.
- Swagger/OpenAPI docs are public only when explicitly enabled.
- `/api/auth/logout` accepts the refresh cookie and is safe to call even after the access token expires.
- `/api/auth/me` and business APIs require Bearer access-token authentication.
- Role checks are enforced on the backend in addition to tenant scope. Forbidden same-company actions return `403`.
- Owners can create, update, enable, disable, and change roles for company managers and technicians.
- Managers can view company users but cannot change them.
- Technicians cannot access user management.
- `/api/public/repair-status/{token}` is public and returns only customer-safe repair status fields.
- Lead attachment upload, listing, download, and delete endpoints require Bearer authentication and tenant-scoped lead access.
- JWT secret and database credentials come from environment variables.
- CORS uses explicit allowed origins and credentials support for browser cookies.

Production note: before real customer use, move secrets to the host/platform secret manager, set refresh cookies to `Secure`, review `SameSite` for the deployed frontend/backend topology, and set `LEADFIX_SWAGGER_ENABLED=false`.

Rate limiting currently uses the servlet request remote address. That is correct for local development. For production behind a reverse proxy or load balancer, configure trusted proxy header handling at the platform/framework edge before relying on forwarded client IP headers.

## Multi-Tenancy Model

Every business entity belongs to a company through `company_id`. The frontend never sends `companyId`; the backend extracts it from the authenticated user and scopes business queries by tenant.

Cross-company access returns `404` where appropriate, so another tenant's records are not disclosed.

Public repair status pages use unguessable per-lead tokens. They do not expose company IDs, user IDs, internal lead IDs, notes, activity history, client database records, or pricing.

Lead attachments are private CRM files. Attachment APIs never expose raw filesystem paths, and cross-company access returns `404`.

Lead and reminder assignments use company-scoped join tables:

- `lead_assignees`: lead, user, company, assigned timestamp, and assigning user.
- `reminder_assignees`: reminder, user, company, assigned timestamp, and assigning user.

Legacy `assignedToUserId` response fields are preserved as the first assignee for older clients. New frontend flows use `assigneeIds[]` in requests and `assignees[]` in responses.

## Pricing Model

LeadFix keeps estimates and final prices separate:

- `estimatedPrice` is the preliminary repair estimate.
- `finalPrice` is the manually confirmed final price.
- Lead API responses include `effectivePrice`, computed as `finalPrice` when present, otherwise `estimatedPrice`.
- If `finalPrice` is empty, the UI displays `estimatedPrice` as the effective final/display price and labels it as estimated.
- If `finalPrice` is set, it overrides the estimate for display and completed revenue calculations.
- The backend never automatically copies `estimatedPrice` into `finalPrice` and never mutates estimates during status changes.

Dashboard `estimatedRevenue` sums estimates for non-cancelled leads. Dashboard `completedRevenue` sums `finalPrice`, falling back to `estimatedPrice`, for completed leads.

## Role-Based Permissions

LeadFix uses three workspace roles:

- `OWNER`: full access to company data and operational workflows.
- `MANAGER`: company-wide operational access for clients, leads, reminders, attachments, dashboard, and activities. User/settings management remains a future feature.
- `TECHNICIAN`: assigned-work access for repair execution. Technicians can view assigned leads, update assigned lead status, add/update notes on assigned leads, upload/download attachments on assigned leads, view assigned reminders, and update assigned reminder status.

Owners can manage team users from the Team page. They can create managers and technicians with an initial password, update names/emails, change manager/technician roles, and enable or disable accounts. Owners cannot create another owner, disable themselves, or demote themselves in the MVP. Managers can view the team but cannot change users. Technicians cannot access user management.

Owners and managers can assign leads and reminders to one employee, multiple employees, or all enabled company employees through searchable employee selectors. Assignment selectors show names, roles, emails, and selected chips; raw user IDs are used only internally in API requests. Technicians cannot reassign work.

Technicians cannot create/update/delete clients, create/full-update/delete leads, delete notes, delete attachments, create/full-update/delete reminders, view dashboard metrics, view the global activity feed, manage users, or fetch public status links. The backend remains the source of truth for all permission decisions; the frontend only hides unavailable actions for usability.

## Local Development

Requirements:

- Java 21
- Maven 3.9+
- Node.js 20+
- Docker and Docker Compose

Create environment settings:

```bash
cp .env.example .env
```

Set `LEADFIX_JWT_SECRET` to at least 32 random characters.

Run backend tests:

```bash
mvn test
```

Run the backend locally against an existing PostgreSQL database:

```bash
mvn -pl leadfix-backend spring-boot:run
```

Run the frontend in Vite dev mode:

```bash
cd leadfix-frontend
cp .env.example .env
npm install
npm run dev
```

Frontend dev URL:

- http://localhost:5173

## Docker Run

Start PostgreSQL, backend, and production frontend:

```bash
docker compose up --build
```

Useful URLs:

- Frontend: http://localhost:3000
- Backend health: http://localhost:8080/api/health
- Actuator health: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html, when `LEADFIX_SWAGGER_ENABLED=true`
- OpenAPI JSON: http://localhost:8080/v3/api-docs, when `LEADFIX_SWAGGER_ENABLED=true`

Docker services:

- `postgres`: PostgreSQL 16 with persistent volume and health check.
- `backend`: Spring Boot API on port `8080`.
- `frontend`: Vite production build served by Nginx on `FRONTEND_PORT`, default `3000`.

## Demo Data

Demo data is optional and disabled by default. It only runs when the Spring `demo` profile is active.

Enable it locally:

```bash
SPRING_PROFILES_ACTIVE=demo docker compose up --build
```

The seed is idempotent. If `demo@leadfix.local` already exists, it skips seeding.

Demo credentials:

```text
Email: demo@leadfix.local
Password: DemoPassword123
```

Seeded data includes:

- Company: `FixPro Service`
- Owner user: `John Smith`
- 5 clients
- 7 repair leads across different statuses
- 5 reminders, including overdue and due-today examples
- Lead notes
- Activity records for clients, leads, status changes, notes, and reminders

Security note: demo credentials should only be used in local/demo environments. Do not enable `SPRING_PROFILES_ACTIVE=demo` for production.

Telegram demo setup is optional. Create a Telegram bot with BotFather, get the bot token and target chat ID, then set `LEADFIX_TELEGRAM_ENABLED=true`, `LEADFIX_TELEGRAM_BOT_TOKEN`, and `LEADFIX_TELEGRAM_CHAT_ID` in `.env`. Demo reminders that are overdue will be picked up by the background notification job.

## Demo Flow

Use this flow for a portfolio walkthrough or screen recording:

1. Start the app with demo data enabled.
2. Log in as `demo@leadfix.local`.
3. Open the dashboard and point out lead counts, overdue reminders, due-today reminders, clients, and revenue.
4. Open clients and search for `Alice`.
5. Open leads and filter by `In progress`.
6. Create a new lead for a repair scenario, such as an iPhone screen replacement, and link it to a client through the searchable selector.
7. Change the lead status from `New` to `In progress`, then to `Ready` or `Completed`.
8. Open the lead details page.
9. Copy the public repair status link and open it in another browser tab to show the customer-facing view.
10. Upload a device photo or receipt to the lead attachments section.
11. Add a note describing the repair update.
12. Create a reminder linked to the lead or client through the searchable selectors.
13. Mark a reminder as completed.
14. Open activities and show the human-readable event timeline.
15. Return to the dashboard and refresh the metrics.

## Screenshots Checklist

Suggested screenshots for a portfolio page:

- Login page.
- Dashboard with seeded metrics.
- Team page for owner-managed employees.
- Clients list with search.
- Leads list with status filters.
- Lead details page with notes and activity timeline.
- Lead details attachments section.
- Public repair status page.
- Reminders page with overdue highlighting.
- Global activities timeline.
- Swagger UI or OpenAPI docs.
- Docker Compose terminal showing healthy services.

## API Format

Successful responses use a common envelope:

```json
{
  "success": true,
  "data": {},
  "message": null,
  "timestamp": "2026-05-18T00:00:00Z"
}
```

Errors use a consistent JSON format:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/example",
  "errors": [],
  "timestamp": "2026-05-18T00:00:00Z"
}
```

## Auth API Examples

Login sets the refresh token as an HttpOnly cookie and returns only the access token in JSON:

```bash
curl -i -c cookies.txt \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@leadfix.local","password":"DemoPassword123"}' \
  http://localhost:8080/api/auth/login
```

Response body:

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJ...",
    "tokenType": "Bearer",
    "expiresInSeconds": 1800,
    "user": {
      "id": 1,
      "companyId": 1,
      "email": "demo@leadfix.local",
      "fullName": "John Smith",
      "role": "OWNER"
    }
  },
  "message": null,
  "timestamp": "2026-05-20T00:00:00Z"
}
```

Refresh sends the cookie and receives a new access token. The backend also rotates and replaces the refresh cookie:

```bash
curl -i -b cookies.txt -c cookies.txt \
  -X POST \
  http://localhost:8080/api/auth/refresh
```

Logout revokes the cookie token if present and clears the browser cookie:

```bash
curl -i -b cookies.txt -c cookies.txt \
  -X POST \
  http://localhost:8080/api/auth/logout
```

If an auth endpoint is called too often from the same client IP, the API returns `429 Too Many Requests`:

```json
{
  "success": false,
  "code": "RATE_LIMIT_EXCEEDED",
  "message": "Too many requests. Please try again later.",
  "path": "/api/auth/login",
  "errors": [],
  "timestamp": "2026-05-21T00:00:00Z"
}
```

Rate-limited responses include `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`, and `Retry-After` headers.

## Environment Variables

Backend:

- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `LEADFIX_CORS_ALLOWED_ORIGINS`
- `LEADFIX_JWT_SECRET`
- `LEADFIX_JWT_ISSUER`
- `LEADFIX_SWAGGER_ENABLED`
- `LEADFIX_REFRESH_COOKIE_NAME`
- `LEADFIX_REFRESH_COOKIE_PATH`
- `LEADFIX_REFRESH_COOKIE_SECURE`
- `LEADFIX_REFRESH_COOKIE_HTTP_ONLY`
- `LEADFIX_REFRESH_COOKIE_SAME_SITE`
- `LEADFIX_REFRESH_COOKIE_MAX_AGE_DAYS`
- `LEADFIX_RATE_LIMIT_ENABLED`
- `LEADFIX_RATE_LIMIT_LOGIN_CAPACITY`
- `LEADFIX_RATE_LIMIT_LOGIN_REFILL_MINUTES`
- `LEADFIX_RATE_LIMIT_REGISTER_CAPACITY`
- `LEADFIX_RATE_LIMIT_REGISTER_REFILL_MINUTES`
- `LEADFIX_RATE_LIMIT_REFRESH_CAPACITY`
- `LEADFIX_RATE_LIMIT_REFRESH_REFILL_MINUTES`
- `LEADFIX_TELEGRAM_ENABLED`
- `LEADFIX_TELEGRAM_BOT_TOKEN`
- `LEADFIX_TELEGRAM_CHAT_ID`
- `LEADFIX_TELEGRAM_REMINDER_FIXED_DELAY_MS`
- `LEADFIX_TELEGRAM_REMINDER_INITIAL_DELAY_MS`
- `LEADFIX_TELEGRAM_TIMEOUT_SECONDS`
- `LEADFIX_TELEGRAM_AUTH_ENABLED`
- `LEADFIX_TELEGRAM_AUTH_MAX_AGE_SECONDS`
- `LEADFIX_TELEGRAM_MINI_APP_URL`
- `LEADFIX_FILE_STORAGE_DIR`
- `LEADFIX_FILE_MAX_SIZE_MB`
- `LEADFIX_FILE_ALLOWED_TYPES`
- `SPRING_PROFILES_ACTIVE`
- `SERVER_PORT`, if required by the host

Frontend:

- `VITE_API_BASE_URL`
- `VITE_SHOW_TELEGRAM_DEBUG`, reserved local-only flag for Telegram diagnostics during development
- `FRONTEND_PORT`, for local Docker port mapping

`VITE_API_BASE_URL` is baked into the frontend build. In production, set it to the public backend API URL, including `/api`.

## Deployment

LeadFix can be deployed to Render, Railway, Fly.io, or a similar container platform as three services:

1. PostgreSQL database.
2. Backend web service from `leadfix-backend/Dockerfile`.
3. Frontend static web service from `leadfix-frontend/Dockerfile`.

Deployment notes:

- Use managed PostgreSQL where possible.
- Store secrets in the platform secret manager.
- Set `LEADFIX_CORS_ALLOWED_ORIGINS` to the public frontend origin only.
- Set `VITE_API_BASE_URL` to the public backend API URL.
- Set `LEADFIX_SWAGGER_ENABLED=false` unless the deployment is a private demo/dev environment.
- Set `LEADFIX_REFRESH_COOKIE_SECURE=true` for HTTPS deployments.
- If the frontend and backend are on different sites, use `LEADFIX_REFRESH_COOKIE_SAME_SITE=None` together with `LEADFIX_REFRESH_COOKIE_SECURE=true`.
- Keep auth rate limiting enabled. For multiple backend replicas, replace or complement the in-memory limiter with a shared store or platform/edge rate limiter.
- Keep `LEADFIX_TELEGRAM_ENABLED=false` unless a valid bot token and chat ID are configured in the platform secret manager.
- Mount persistent storage for `LEADFIX_FILE_STORAGE_DIR` if using local filesystem attachments. For multi-instance deployments, replace local storage with shared object storage such as S3 or MinIO.
- Do not use sample passwords or sample JWT secrets in production.
- Keep `SPRING_PROFILES_ACTIVE=demo` off in production.
- Flyway runs migrations automatically at backend startup.

## Production Readiness Notes

Already implemented:

- Tenant-scoped backend services.
- Role-based permissions for owner, manager, and technician workflows.
- Flyway migrations.
- JWT auth baseline.
- Hashed passwords.
- Hashed refresh tokens with rotation, reuse detection, and token-family revocation.
- HttpOnly refresh-token cookies for browser sessions.
- In-memory IP-based rate limiting for sensitive auth endpoints.
- Configurable Swagger/OpenAPI exposure.
- Optional Telegram reminder notification delivery.
- Local filesystem lead attachments.
- Dockerized backend and frontend.
- Backend and frontend health checks.
- Swagger/OpenAPI.

Recommended before real customer data:

- Add CI pipeline with backend tests, frontend build, and dependency audit.
- Add frontend E2E tests for the demo flow.
- Add backups, monitoring, and log aggregation.
- Move auth rate limiting to a shared store or edge layer when running multiple backend instances.
- Add per-user notification preferences and richer Telegram onboarding.
- Move attachments to S3/MinIO or another durable object store before running multiple backend replicas.
- Schedule periodic cleanup for expired/revoked refresh tokens. The service cleanup method exists, but no scheduler is enabled yet.

## Phase 7B — Secure Cookie Authentication

Phase 7B moved browser refresh-token storage out of JavaScript-accessible storage and into an HttpOnly cookie.

Implemented behavior:

- Login and registration set `leadfix_refresh_token` as an HttpOnly cookie scoped to `/api/auth`.
- Auth responses no longer include `refreshToken` in JSON.
- Refresh requests read the cookie, rotate the refresh token, return a new access token, and set a replacement cookie.
- Logout reads the cookie if present, revokes that token, clears the cookie, and returns success.
- The frontend stores only the access token locally for now and sends credentials with API requests so the browser can include auth cookies.
- CORS allows credentials and must use explicit frontend origins, never `*`.

Cookie configuration:

- `LEADFIX_REFRESH_COOKIE_NAME`, default `leadfix_refresh_token`
- `LEADFIX_REFRESH_COOKIE_PATH`, default `/api/auth`
- `LEADFIX_REFRESH_COOKIE_SECURE`, default `false` for local development
- `LEADFIX_REFRESH_COOKIE_HTTP_ONLY`, default `true`
- `LEADFIX_REFRESH_COOKIE_SAME_SITE`, default `Lax`
- `LEADFIX_REFRESH_COOKIE_MAX_AGE_DAYS`, optional override; otherwise aligned with the refresh token TTL

## Phase 7C — Rate Limiting

Phase 7C added in-memory IP-based rate limiting for sensitive authentication endpoints.

Protected endpoints and local defaults:

- `POST /api/auth/login`: 5 attempts per minute per client IP.
- `POST /api/auth/register`: 3 attempts per minute per client IP.
- `POST /api/auth/refresh`: 20 attempts per minute per client IP.
- `POST /api/auth/logout`: not rate-limited by default.

Configuration:

- `LEADFIX_RATE_LIMIT_ENABLED`, default `true`
- `LEADFIX_RATE_LIMIT_LOGIN_CAPACITY`, default `5`
- `LEADFIX_RATE_LIMIT_LOGIN_REFILL_MINUTES`, default `1`
- `LEADFIX_RATE_LIMIT_REGISTER_CAPACITY`, default `3`
- `LEADFIX_RATE_LIMIT_REGISTER_REFILL_MINUTES`, default `1`
- `LEADFIX_RATE_LIMIT_REFRESH_CAPACITY`, default `20`
- `LEADFIX_RATE_LIMIT_REFRESH_REFILL_MINUTES`, default `1`

When a limit is exceeded, the backend returns the common JSON error format with HTTP `429`, code `RATE_LIMIT_EXCEEDED`, and rate-limit headers. The limiter intentionally does not trust `X-Forwarded-For` yet; production deployments behind proxies should add trusted proxy handling or use the platform's edge limiter.

## Phase 7D — Swagger Restriction

Phase 7D made Swagger UI and OpenAPI exposure environment-controlled.

Local/dev/demo behavior:

- `LEADFIX_SWAGGER_ENABLED=true` by default.
- `/swagger-ui.html`, `/swagger-ui/**`, and `/v3/api-docs/**` are available without authentication.
- Health endpoints remain public.
- Business APIs under `/api/**` still require Bearer access-token authentication unless explicitly public auth endpoints.

Production behavior:

- Set `LEADFIX_SWAGGER_ENABLED=false`.
- Springdoc disables the OpenAPI and Swagger UI handlers.
- `/v3/api-docs` and `/swagger-ui.html` return unavailable responses, currently `404 NOT_FOUND`.
- Auth, health, CORS, refresh-cookie, and rate-limit behavior are unchanged.

Configuration:

- `LEADFIX_SWAGGER_ENABLED`, default `true`
- `springdoc.api-docs.enabled=${LEADFIX_SWAGGER_ENABLED:true}`
- `springdoc.swagger-ui.enabled=${LEADFIX_SWAGGER_ENABLED:true}`
- `app.swagger.enabled=${LEADFIX_SWAGGER_ENABLED:true}` for application-level context/documentation

## Phase 8A — Telegram Notifications

Phase 8A added optional Telegram notifications for due reminders.

Behavior:

- Telegram delivery is disabled by default.
- A scheduled backend job runs every 60 seconds by default.
- The job finds `OPEN` reminders where `dueAt <= now` and `notificationSentAt` is empty.
- Each due reminder is sent through the configured bot to the assigned employee's linked Telegram chat when available, otherwise to the configured fallback chat when present.
- Successfully delivered reminders are marked with `notificationSentAt`.
- Failed deliveries increment `notificationAttempts` and store a trimmed `notificationError`.
- Completed and cancelled reminders are ignored.
- Already notified reminders are ignored, so each reminder is sent only once after success.
- Notification delivery creates activity events: `REMINDER_NOTIFICATION_SENT` or `REMINDER_NOTIFICATION_FAILED`.

Message format:

```text
LeadFix Reminder

Title: Call customer
Lead: Alice Customer - iPhone 13
Client: Alice Customer
Due: 2026-05-21 10:00 UTC
Status: OPEN
```

Configuration:

- `LEADFIX_TELEGRAM_ENABLED`, default `false`
- `LEADFIX_TELEGRAM_BOT_TOKEN`, required only when Telegram is enabled
- `LEADFIX_TELEGRAM_CHAT_ID`, required only when Telegram is enabled
- `LEADFIX_TELEGRAM_REMINDER_FIXED_DELAY_MS`, default `60000`
- `LEADFIX_TELEGRAM_REMINDER_INITIAL_DELAY_MS`, default `60000`
- `LEADFIX_TELEGRAM_TIMEOUT_SECONDS`, default `5`

Local/demo setup:

1. Create a Telegram bot with BotFather.
2. Send a message to the bot or add it to the target chat.
3. Find the target chat ID.
4. Set the Telegram env vars in `.env`.
5. Start the backend; overdue open reminders are picked up by the scheduled job.

Limitations:

- This MVP uses one bot token for the deployment and can use one fallback target chat ID.
- Per-user Telegram linking exists for employees, but per-user notification preferences are still future work.
- The job runs inside the backend process. Multi-instance deployments should use a distributed lock or external worker to avoid duplicate attempts.
- "Due soon" reminders are not sent separately yet; Phase 8A sends reminders once they are due or overdue.
- Bot tokens are never logged and should be stored only in environment/platform secrets.

## Phase 8B — Public Repair Status Page

Phase 8B added customer-facing repair status pages that do not require CRM login.

Behavior:

- Every lead receives a unique `publicStatusToken` automatically when it is created.
- Authenticated staff can fetch a copyable public link from `GET /api/leads/{id}/public-link`.
- Customers can open `/repair-status/{token}` in the frontend.
- The frontend reads `GET /api/public/repair-status/{token}` without authentication.
- Invalid tokens return `404`.
- The public response only includes safe status fields: customer name, device type/model, status, and lifecycle dates.
- Internal notes, activity timeline, prices, company IDs, user IDs, internal lead IDs, client records, and phone numbers are not exposed.

Public API example:

```bash
curl http://localhost:8080/api/public/repair-status/<public-status-token>
```

Example response:

```json
{
  "success": true,
  "data": {
    "customerName": "Alice Customer",
    "deviceType": "Phone",
    "deviceModel": "iPhone 13",
    "status": "IN_PROGRESS",
    "createdAt": "2026-05-21T09:00:00Z",
    "updatedAt": "2026-05-21T10:00:00Z",
    "completedAt": null,
    "cancelledAt": null
  },
  "message": null,
  "timestamp": "2026-05-21T10:00:00Z"
}
```

Security notes:

- Treat public status links like customer-facing secret URLs.
- Token generation is automatic and tokens are not editable from the UI.
- The public endpoint is deliberately read-only and tenant data is reached only through the token lookup.
- Future production hardening could add token rotation, expiry, and optional public messages controlled by staff.

## Phase 8C — File Attachments

Phase 8C added private file attachments for repair leads.

Behavior:

- Authenticated staff can upload files from the lead details page.
- Attachments belong to the same company and lead as the repair order.
- Staff can list, download, and delete lead attachments.
- Upload and delete actions create activity events: `ATTACHMENT_UPLOADED` and `ATTACHMENT_DELETED`.
- The API response exposes safe metadata only: attachment ID, lead ID, original filename, content type, size, created date, and uploader name/email.
- Raw filesystem paths are stored internally and are not returned to the frontend.

Storage strategy:

- MVP storage uses the backend local filesystem.
- Default storage directory: `./uploads`.
- Docker Compose mounts a persistent `leadfix-uploads` volume at `/app/uploads`.
- Files are stored under tenant/lead subfolders with server-generated filenames.
- Existing local files are not scanned automatically; the database metadata is the source of truth.

Configuration:

- `LEADFIX_FILE_STORAGE_DIR`, default `./uploads` locally and `/app/uploads` in Docker.
- `LEADFIX_FILE_MAX_SIZE_MB`, default `10`.
- `LEADFIX_FILE_ALLOWED_TYPES`, default `image/jpeg,image/png,image/webp,application/pdf`.

Attachment API:

```bash
curl -H "Authorization: Bearer <access-token>" \
  -F "file=@device-photo.jpg" \
  http://localhost:8080/api/leads/1/attachments
```

```bash
curl -H "Authorization: Bearer <access-token>" \
  http://localhost:8080/api/leads/1/attachments
```

```bash
curl -H "Authorization: Bearer <access-token>" \
  -OJ \
  http://localhost:8080/api/leads/1/attachments/1/download
```

Security notes:

- Attachment endpoints require JWT authentication.
- Every operation verifies that the lead and attachment belong to the current user's company.
- Cross-company lead or attachment access returns `404`.
- The backend validates content type and file size.
- Original filenames are sanitized; stored filenames are generated server-side.
- Public repair status pages do not expose attachments.
- Local filesystem storage is suitable for the MVP/demo. Production multi-replica deployments should use shared object storage and malware scanning.

## Phase 8D — Role-Based Permissions

Phase 8D added role-aware backend authorization and matching frontend action visibility.

Permission model:

- `OWNER`: full company access across clients, leads, lead status changes, notes, reminders, attachments, dashboard, activities, and public status links.
- `MANAGER`: company-wide operational access across clients, leads, lead status changes, reminders, attachments, dashboard, activities, and public status links. User and settings administration is still future work.
- `TECHNICIAN`: assigned repair workflow access only.

Technician behavior:

- Lead list is restricted to leads assigned to the current technician.
- Lead detail, status updates, notes, attachments, and lead activity are allowed only for assigned leads.
- Reminder list is restricted to reminders assigned to the current technician.
- Reminder status updates are allowed only for assigned reminders.
- Client CRUD, lead creation/full edits/deletes, reminder creation/full edits/deletes, note deletion, attachment deletion, dashboard metrics, global activities, and public-link retrieval return `403`.

Security behavior:

- Tenant isolation is still evaluated before object-level permission checks for entity lookups, so cross-company access continues to return `404`.
- Same-company actions blocked by role return the common JSON error format with HTTP `403` and code `FORBIDDEN`.
- Public repair status pages remain unauthenticated and customer-safe.
- The frontend hides unavailable navigation and destructive/create actions for technicians, but backend authorization is the source of truth.

## Phase 9B — Effective / Final Price Logic

Phase 9B made price display and completed revenue more realistic when staff have entered an estimate but have not confirmed a final price.

Business rule:

- `estimatedPrice` remains the preliminary repair estimate.
- `finalPrice` remains the manually confirmed final price.
- `effectivePrice` is computed in lead API responses as `finalPrice ?? estimatedPrice`.
- Lead list and lead details display the effective final price. If the value comes from the estimate, the UI labels it as estimated.
- Dashboard `completedRevenue` sums `finalPrice ?? estimatedPrice` for completed leads.
- Dashboard `estimatedRevenue` still sums `estimatedPrice` for non-cancelled leads.
- Lead updates never automatically copy `estimatedPrice` into `finalPrice` and never overwrite the estimate when a final price is entered.

## Phase 9C — Mobile Responsiveness

Phase 9C improved the frontend for narrow screens and future Telegram Mini App experiments.

Responsive behavior:

- The desktop sidebar becomes a compact horizontal top navigation on tablet and phone widths.
- Main content uses tighter spacing on small screens and avoids page-level horizontal overflow.
- Dashboard metrics and dashboard panels collapse into single-column layouts.
- Client, lead, and reminder tables become card-style mobile lists on phone widths.
- Forms and modals switch to single-column layouts with full-width touch-friendly actions.
- Lead details, notes, attachments, activity timeline, and public status panels stack cleanly.
- The public repair status page is optimized for phone screens because it is customer-facing.

Current limitations:

- This is responsive web behavior, not a dedicated Telegram Mini App SDK integration yet.
- Dense filters still favor the existing CRM controls; future work can add a more native mobile filter drawer.
- File previews are not yet optimized for mobile beyond upload/download usability.

## Phase 9D — Better Kanban / Status UX

Phase 9D improved the repair-order status workflow on the Leads page.

Implemented behavior:

- The Leads page now has `List` and `Board` view modes.
- List view keeps the existing paginated table for dense scanning and editing.
- Board view groups leads into repair status columns: New, In progress, Waiting parts, Ready, Completed, and Cancelled.
- Board cards show customer, phone, device, effective price, source, and updated date.
- Each board card links to the lead details page.
- Each board card has a `Move to` status selector that uses the existing `PATCH /api/leads/{id}/status` endpoint.
- Existing search, source, client, and status filters still apply in both views.
- On mobile, board columns stack vertically so the page avoids horizontal overflow.
- Role behavior still comes from the backend. Owners and managers see company-wide leads; technicians see assigned leads and can move statuses only when permitted.

Current limitations:

- Board mode uses the existing paginated leads API with a larger page size for MVP.
- Drag-and-drop status movement is intentionally left for future work.
- There is no dedicated backend Kanban endpoint yet.

## Phase 9H — Export / Reporting

Phase 9H added business-friendly CSV exports for owner/manager reporting workflows.

Implemented exports:

- `GET /api/leads/export` exports repair orders and supports the same reporting filters as the Leads page: search, status, source, client, assigned employee, and created date range. Pagination does not limit the export.
- `GET /api/clients/export` exports clients and supports the existing client search filter.
- `GET /api/reminders/export` exports reminders and supports status, lead, client, assigned employee, due range, and overdue filters.
- The frontend adds `Export CSV` buttons on Leads, Clients, and Reminders pages. Exports respect the active filters on each page.
- Empty result sets export a headers-only CSV so the file structure stays predictable.

CSV behavior:

- Responses use `Content-Type: text/csv;charset=UTF-8`.
- Responses include `Content-Disposition: attachment` with filenames such as `leadfix-leads.csv`.
- CSV output includes a UTF-8 BOM for better Excel compatibility.
- Values with commas, quotes, or line breaks are escaped safely.
- Lead exports include `Effective Price`, computed as `finalPrice ?? estimatedPrice`.

Permissions:

- Owners and managers can export company data.
- Technicians cannot export CSV reports in the MVP. Technician workflows stay focused on assigned leads and reminders.
- All export queries remain tenant-scoped by `company_id`; cross-company data is never included.

Limitations and future reporting roadmap:

- CSV export is generated synchronously in the backend process, which is appropriate for MVP-sized datasets.
- PDF reports, scheduled email reports, accounting-specific formats, saved report presets, and background export jobs are future work.
- Very large production exports should move to asynchronous jobs with download links and retention policies.

## Phase 9I — Mobile UX Hardening

Phase 9I tightened the responsive CRM shell after Kanban, activity filters, team management, export buttons, and searchable selectors increased UI density.

Implemented behavior:

- Page-level horizontal overflow is suppressed and core app containers use `min-width: 0` so dense controls shrink inside the viewport.
- Header actions and export/create buttons wrap on tablet and stack into full-width touch targets on phone widths.
- Filter toolbars collapse into single-column layouts on mobile, with full-width searchable selectors and accessible Apply/Clear actions.
- Activity filters, active chips, metadata chips, and dropdowns wrap safely and avoid pushing the page wider than the viewport.
- Client, lead, reminder, and team tables switch to card-style rows earlier, around small-tablet widths, so phones do not rely on horizontal table scrolling.
- Kanban remains a stacked status-board on mobile, with one status group per row and full-width cards/status controls.
- Lead details, attachments, notes, public links, pagination, and modal forms keep touch-friendly spacing on narrow screens.

Telegram Mini App readiness notes:

- The frontend remains a responsive web app, not a Telegram Mini App SDK integration yet.
- The current layout is designed to behave well in narrow embedded webviews around 390px and 430px wide.
- Future Telegram Mini App work can add platform-specific safe-area handling, haptic/back-button integration, and a lighter mobile filter drawer.

## Phase 9J — Interactive Dashboard and Filter Navigation

Phase 9J tightened the handoff between dashboard metrics and operational pages.

Implemented behavior:

- Dashboard summary cards deep-link into filtered Leads and Reminders pages.
- Lead status summary cards apply a matching status filter and keep URL query params in sync.
- Reminder status summary cards apply a matching status filter and keep URL query params in sync.
- Leads now restore filter state from URL query params on page load.
- Reminders now restore status, overdue, due-today, lead, and client filters from URL query params on page load.
- Dashboard demo tips can be dismissed and stay hidden with `localStorage` until the browser storage is cleared.
- Lead and reminder summary cards keep showing counts based on non-status filters instead of collapsing to the currently selected status only.
- Shared searchable selectors now keep the selected value inside the control with an inline clear button, so selecting an item no longer pushes neighboring fields downward.

## Phase 9K — Basic EN/RU UI Language Support

Phase 9K adds a lightweight frontend language layer without changing backend enum values or API contracts.

Implemented behavior:

- The frontend now has an `EN / RU` language toggle in the authenticated app header.
- The same language toggle is available on auth screens and the public repair status page.
- The selected language is persisted in `localStorage` under `leadfix.language`.
- The default language remains English.
- Main navigation, auth screens, dashboard, clients, leads, reminders, activities, team management, and the public repair status page now use display-label translation where practical.
- Status, role, and activity-type labels are translated for display only. Internal enum values sent to or received from the backend remain unchanged.
- Shared searchable selectors now localize their internal states such as searching / empty results.

Cyrillic CSV behavior:

- CSV exports remain backend-generated and keep English column headers for MVP.
- Cyrillic client names, customer names, notes, and sources are preserved in exported data.
- Backend CSV responses already use `Content-Type: text/csv;charset=UTF-8`.
- CSV output already includes a UTF-8 BOM, which improves compatibility with Excel and Numbers for Cyrillic content.
- No API changes were required for CSV export in this phase.

Current limitations:

- This is a lightweight dictionary-based solution, not a full ICU/pluralization i18n system.
- Some backend-originated validation and error messages can still appear in English because the backend remains language-agnostic in the MVP.
- CSV headers remain English for now; localized report headers are a future enhancement.

## Phase 9L — Dark Mode

Phase 9L adds a frontend-only light/dark theme toggle across the CRM.

Implemented behavior:

- The app header now includes a theme toggle next to the existing language controls.
- Auth screens and the public repair status page also expose the same theme control.
- The selected theme is persisted in `localStorage` under `leadfix.theme`.
- On first load, the frontend falls back to the browser's `prefers-color-scheme` value when no saved theme exists.
- The initial theme is applied before React renders to avoid a flash of mismatched light/dark UI.

Theme coverage:

- App shell, sidebar, top header, cards, tables, forms, modals, kanban board, notes, attachments, activity timeline, and public status page all use shared CSS theme variables.
- Searchable selectors, dropdown menus, empty states, and inline alerts are theme-aware.
- Existing EN/RU language toggle behavior remains unchanged and works in both themes.

Current limitations:

- The auth hero/brand illustration keeps its branded gradient treatment in both themes instead of switching to a fully separate dark variant.
- Status and role badges are theme-tuned, but they intentionally preserve their semantic accent colors across light and dark mode.

## Telegram-native UX foundation

LeadFix now includes a frontend Telegram Mini App foundation layer without changing the normal browser workflow.

Implemented behavior:

- The frontend detects whether it is running inside Telegram WebApp and exposes that state through a shared Telegram context.
- Telegram WebApp initialization is safe and optional: `ready()` and `expand()` are called only when the SDK is present.
- The app syncs the initial theme from Telegram `colorScheme` only when the user has not already chosen a saved theme locally.
- Telegram Back Button support is route-aware. It appears on nested/detail pages such as lead details and the public repair-status page, and stays hidden on main workspace routes.
- The Back Button uses router history when available; if Telegram opens a page without local history, it falls back to `/leads` for technicians, `/dashboard` for owners/managers, and `/login` for unauthenticated public routes.
- Telegram haptic feedback is available through a shared helper and is used for successful lead/reminder form saves, lead status changes, reminder completion, note saves, and attachment upload success.
- Telegram Main Button preparation is available through shared helper methods, but it is not forced into existing modals yet.
- Telegram `start_param` is parsed into a small helper structure to prepare future deep links such as lead, reminder, or repair-status opens.
- Safe-area insets and Telegram viewport height are respected through CSS variables so sticky mobile nav, content, public status pages, and modals are less likely to clip inside the WebView.

Browser compatibility:

- Outside Telegram, the app behaves like the existing browser app.
- If the Telegram SDK is absent, all Telegram helpers become safe no-ops.
- EN/RU toggles, dark mode, JWT auth, exports, Kanban, and responsive browser layouts keep their existing behavior.

Future Telegram work:

- Server-side Telegram auth validation using `initData`.
- Deep-link routing based on parsed `start_param`.
- Telegram Main Button flows for modal forms and high-intent actions.
- Optional Telegram haptics for more actions such as copy/share or Kanban interactions.
- Telegram-specific back-stack and close-confirmation behavior where useful.

## Telegram Mini App Authentication

LeadFix now supports Telegram Mini App login for CRM users whose Telegram account has already been linked to their normal LeadFix user account.

Implemented behavior:

- Browser email/password registration and login remain unchanged.
- Telegram login uses `POST /api/auth/telegram` with the raw Telegram WebApp `initData`.
- The backend validates `initData` server-side before trusting any Telegram user data.
- Linked Telegram users receive the same normal LeadFix session as email/password login: JSON access token plus HttpOnly refresh-token cookie.
- Refresh token rotation, reuse detection, token-family revocation, and logout behavior remain unchanged.
- Unlinked Telegram users receive `409 TELEGRAM_ACCOUNT_NOT_LINKED` and must log in with email/password first.
- Authenticated users inside Telegram can link their account through `POST /api/auth/telegram/link`.
- Authenticated users can unlink Telegram through `POST /api/auth/telegram/unlink`.
- One Telegram user can be linked to only one LeadFix user.
- Linked users store a verified Telegram user id and chat id from validated Telegram `initData`. Telegram usernames are display/contact hints only and are not trusted as delivery targets.

Telegram auth validation:

- The backend parses raw `initData`, removes `hash`, sorts the remaining key/value pairs, and builds Telegram's `data_check_string`.
- The HMAC secret key is derived from the configured bot token using Telegram WebApp rules.
- The received hash is compared with a constant-time comparison.
- `auth_date` must be fresh according to `LEADFIX_TELEGRAM_AUTH_MAX_AGE_SECONDS`.
- Invalid, expired, malformed, or disabled Telegram auth returns a generic `401`.
- The bot token and full `initData` are never logged.

Configuration:

- `LEADFIX_TELEGRAM_BOT_TOKEN`: Telegram bot token from BotFather. Also used by reminder notifications.
- `LEADFIX_TELEGRAM_AUTH_ENABLED`: enables Telegram auth. Default: `false`.
- `LEADFIX_TELEGRAM_AUTH_MAX_AGE_SECONDS`: maximum accepted age for Telegram `auth_date`. Default: `86400`.

Local/demo notes:

- Telegram login only appears in the frontend when the app runs inside Telegram WebApp and `initData` is available.
- For local browser testing, continue using email/password login.
- For local Mini App testing, expose the frontend/backend through HTTPS tunneling or a deployed demo URL configured in BotFather.
- Telegram account linking is intentionally link-first in the MVP; the app does not auto-create CRM users from Telegram identities.

Future Telegram roadmap:

- Optional Telegram-native Main Button flows for modal form submissions.
- Per-user notification preferences and richer bot-assisted onboarding.

## Telegram Mini App Deep Links

LeadFix supports Telegram Mini App deep links through Telegram `startapp` / WebApp `start_param` values.

Supported start params:

- `lead_123` opens `/leads/123`.
- `reminder_55` opens `/reminders?highlight=55`.
- `repair_TOKEN` opens `/repair-status/TOKEN`.
- `link_TOKEN` prepares a Telegram employee invite confirmation after login.
- `dashboard` opens `/dashboard`.
- `leads` opens `/leads`.
- `reminders` opens `/reminders`.

Routing behavior:

- The frontend reads `start_param` from the launch `startapp` query parameter, Telegram's `tgWebAppStartParam` query parameter, raw Telegram WebApp `initData`, and finally `initDataUnsafe.start_param` as a runtime fallback.
- Inside Telegram, a valid start param is applied after auth/session restore.
- If the user is not authenticated, the intended deep-link route is preserved and used after email/password or Telegram login.
- Unknown or malformed start params fall back to `/leads` for technicians and `/dashboard` for owners/managers.
- Reminder links use `highlight=<id>` to scroll the reminder into view and apply a temporary visual highlight when the reminder is present in the loaded list.

Notification URL generation:

- Configure `LEADFIX_TELEGRAM_MINI_APP_URL` with the public Telegram Mini App URL, for example `https://t.me/LeadFixWorkspaceBot/app`.
- Reminder Telegram notifications include Mini App buttons for the linked lead and public repair status when the base URL is configured.
- Generated URLs append `startapp=<param>` to the configured base URL.
- Both Telegram URL modes are supported:
  - main bot Mini App URL: `https://t.me/<bot_username>?startapp=lead_123`
  - short-name Mini App URL: `https://t.me/<bot_username>/<short_name>?startapp=lead_123`
- The backend uses the configured `LEADFIX_TELEGRAM_MINI_APP_URL` as-is, validates that it is a real HTTP(S) URL, and appends or replaces `startapp` safely.
- Optional local debugging: set `LEADFIX_TELEGRAM_DEBUG_LINKS_ENABLED=true` and call `/api/debug/telegram/links?reminderId=123&leadId=456&route=reminders` while authenticated to inspect the exact generated URLs.

Troubleshooting:

- Send one of the generated deep links as a plain Telegram message and tap it manually.
- If the plain link does not open the Mini App, the BotFather Mini App base URL or short name is wrong.
- If the plain link opens the app but not the target page, add or enable development-only Telegram diagnostics and inspect:
  - `location.search`
  - `tgWebAppStartParam`
  - `initData start_param`
  - chosen `start_param` source
  - parsed route

Security notes:

- Deep links are navigation hints only. They do not bypass JWT auth, role checks, tenant scope, or public repair-status token lookup.
- Technicians who open links to forbidden workspace areas are redirected to their allowed leads workflow.
- Malformed start params are ignored safely.

Current limitations:

- Reminder highlight works against the currently loaded reminder list. If the reminder is missing, inaccessible, or outside the loaded page, the page falls back gracefully without crashing.
- Telegram Main Button deep-link actions remain future work.

## Telegram Employee Invites and Personal Notifications

LeadFix now supports owner-generated Telegram invite links for employees and safer personal notification routing.

Implemented behavior:

- Team users expose Telegram status as `Linked`, `Invite pending`, or `Not linked`.
- Owners can generate or regenerate a Telegram invite from the Team page.
- Invite links use the configured Mini App base URL and `startapp=link_<token>`.
- Employees open the invite inside Telegram, log in with their normal CRM account if needed, and confirm linking that Telegram account to their own CRM user.
- Invite links route authenticated employees to `/profile`, where Telegram account linking and invite confirmation live.
- `POST /api/auth/telegram/link-invite` validates Telegram `initData`, checks the invite token, verifies the authenticated CRM user is the invited user, and then links the Telegram account.
- Successful invite linking clears the invite token.
- The Profile page shows the current CRM account, Telegram linked/not-linked status, Mini App self-link action, an "Open Telegram bot" link from the configured `LEADFIX_TELEGRAM_MINI_APP_URL`, invite confirmation, and unlink confirmation.
- The public, token-free `GET /api/public/telegram/config` endpoint exposes only the configured Mini App/bot URL so the web Profile page can open Telegram without hardcoding a bot username.
- Normal CRM pages do not show persistent Telegram linking banners; Telegram account controls are intentionally centralized in Profile.
- The Team page can store an optional Telegram username as a contact hint, but username alone never counts as linked and is never used for sending private CRM notifications.
- Telegram debug diagnostics were removed from normal app screens. Keep any future diagnostics behind development-only flags such as `VITE_SHOW_TELEGRAM_DEBUG=true`.

Notification routing:

- Due reminder notifications are sent to every selected reminder assignee with a verified `telegram_chat_id`.
- If selected assignees are missing Telegram links, LeadFix sends an owner fallback notification listing those employees.
- If no owner Telegram link exists, LeadFix uses `LEADFIX_TELEGRAM_CHAT_ID` as the final fallback when configured.
- If neither personal recipients nor owner/global fallback exists, the reminder notification is marked failed with a safe error.
- Lead assignment/reassignment sends Telegram notifications to newly assigned linked employees.
- If newly assigned lead employees are missing Telegram links, the owner receives a fallback message listing them.
- Lead assignment messages include customer, phone, service/device, status, assigned employee, created date, and a trimmed problem-description preview.
- Due reminder messages include title, reminder note/description, linked lead/client context, due time, assigned employees, and a trimmed lead-problem preview.
- Telegram action buttons remain limited to `Open Lead` and `Open Repair Status` when a public status token exists. `Open Reminder` was intentionally removed from notification UX.

Reminder assignment UX:

- Lead create/edit forms support selecting one, multiple, or all responsible employees.
- Reminder create/edit forms ask for responsible employees first, then client, optional lead, title, description, and due date.
- After employees are selected, the client selector is limited to clients accessible to at least one selected employee.
- After a client is selected, the lead selector is limited to leads for that client that are accessible to at least one selected employee.
- Owner and manager assignees have company-wide client/lead access; technician assignees are limited to their assigned leads.
- Backend validation enforces the same employee/client/lead compatibility on reminder create/update; frontend filtering alone is not trusted.
- Owner-only companies automatically fall back to assigning the owner when no assignee is supplied.
- Existing single-assignee fields remain in responses for compatibility, but `assignees[]` is the preferred multi-assignee field.

Security notes:

- Telegram identity is trusted only after server-side validation of raw WebApp `initData`.
- The Profile bot link exposes only the configured public Mini App URL; bot tokens and Telegram `initData` are never returned by that config endpoint.
- Invite tokens are random, single-user, tenant-scoped, and cleared after successful use.
- A CRM user cannot consume another employee's invite.
- A Telegram account already linked to one CRM user cannot be linked to another.
- Bot tokens and full `initData` are never logged.

## Phase 9E — User Management UI

Phase 9E added owner-managed company users.

Implemented behavior:

- `GET /api/users` returns company users for owners and managers.
- `POST /api/users` lets owners create managers and technicians with an initial password.
- `PUT /api/users/{id}` lets owners update a user's full name and email.
- `PATCH /api/users/{id}/enabled` lets owners enable or disable a user.
- `PATCH /api/users/{id}/role` lets owners switch a user between manager and technician.
- User responses expose only safe fields: ID, full name, email, role, enabled status, and timestamps.
- Password hashes are never returned.
- Disabled users cannot log in.
- The frontend adds a Team page. Owners can manage users; managers can view team members read-only if they open the route; technicians do not see the route and receive a restricted-access state.

Role rules and limitations:

- Owners cannot create another owner in the MVP.
- Owners cannot disable their own account.
- Owners cannot demote themselves.
- Users are not deleted; disabling is the MVP offboarding flow.
- The owner sets an initial password manually. Invite emails and password reset flows are future work.

## Phase 9E Fix — Technician Default Route

Phase 9E follow-up tightened technician routing.

Behavior:

- Owners and managers land on `/dashboard` after login by default.
- Technicians land on `/leads` after login by default.
- If a technician restores a session or manually opens `/dashboard`, `/clients`, `/activities`, or `/team`, the frontend redirects them to `/leads` instead of briefly showing a forbidden workspace area.
- Technician navigation only exposes assigned-work areas: Leads and Reminders.

Backend role permissions remain the source of truth. The frontend route behavior is a UX guard to avoid confusing dashboard flashes.

## Phase 9F — Better Assignment UX

Phase 9F replaced raw assignment IDs with employee selectors.

Implemented behavior:

- Lead create/edit forms use a searchable employee selector for `assignedToUserId`.
- Reminder create/edit forms use a searchable employee selector for `assignedToUserId`, placed first so staff choose the responsible employee before linking the client/lead details.
- Employee selector options come from `GET /api/users`, available to owners and managers.
- Selectors search by full name, email, and role.
- Selectors show employees as `Name · ROLE · email`.
- Only enabled managers and technicians are shown as assignment targets in the UI.
- Assignment remains optional for leads and reminders when the backend field is nullable.
- Lead details display the assigned employee as name, role, and email, or `Unassigned`.
- Reminder list rows display assigned employee context, or `Unassigned`.
- Lead and reminder API responses now include optional assignment display fields: `assignedToUserName`, `assignedToUserEmail`, and `assignedToUserRole`.

Limitations:

- Assignment changes from lead details are handled through the existing lead edit workflow on the Leads page for now.
- The frontend filters assignment options for enabled managers and technicians; the backend still validates company scope and remains the permission authority.

## Phase 9F Follow-up — Guided Lead and Reminder Selectors

Lead and reminder forms now reduce duplicate data entry and inconsistent links.

Implemented behavior:

- Lead create/edit forms put the client selector first.
- Selecting a client fills the editable customer name and phone fields from the client record.
- Changing the selected client refreshes those customer fields.
- Clearing the selected client also clears the linked customer name and phone fields so staff do not accidentally save stale customer data.
- Reminder create/edit forms put the client selector before the lead selector.
- The reminder lead selector is filtered to leads that belong to the selected client.
- Changing the selected reminder client clears an incompatible selected lead.
- Client-only reminders remain supported; staff can select a client and save without linking a lead.

Limitations:

- The customer fields on leads remain editable after autofill to preserve existing repair-order workflows and imported/manual lead data.
- Reminder lead filtering uses the existing paginated `GET /api/leads?clientId=...` endpoint.

## Phase 9G — Activity Filtering Polish

Phase 9G made the company activity timeline easier to search and read for owner/manager workflows.

Implemented behavior:

- The global Activities page supports filters for activity type, lead, client, actor/user, and created date range.
- Lead and client filters use searchable selectors instead of raw database IDs.
- Actor filtering uses company users from `GET /api/users` and displays names, roles, and emails.
- Active filters are shown as readable chips with a single clear action.
- Pagination resets when filters are applied and continues to work with active filters.
- Empty states now explain when the selected filters produced no results.
- The activity type dropdown uses readable labels such as `Status changed`, `Reminder completed`, `Telegram sent`, and `Attachment uploaded`.
- Backend `GET /api/activities` accepts optional `actorUserId`, `createdFrom`, and `createdTo` parameters in addition to the existing `leadId`, `clientId`, and `type` filters.

Role and security behavior:

- Owners and managers can use the global activity timeline and all filters.
- Technicians remain restricted from the global Activities route by frontend navigation and backend authorization.
- Activity queries remain tenant-scoped by `company_id`.
- Actor, lead, and client filters resolve only records from the current company; cross-company lookups continue to return `404`.

Limitations:

- Date filtering is based on activity `createdAt`.
- The actor selector loads company users through the existing users endpoint; this is intended for owner/manager use.
- The lead-specific activity endpoint keeps its lighter filter set for now.

## Phase 9G UX Polish

Phase 9G UX polish tightened the activity filter toolbar and dropdown behavior.

Implemented behavior:

- Searchable selectors now close when the user clicks outside, presses `Escape`, or chooses an item.
- Active filter chips are interactive remove buttons, not just labels. Clicking the `×` clears the actual filter state and reloads the timeline.
- The filter toolbar uses a cleaner two-row layout so fields, action buttons, and chips align more evenly on desktop and wrap safely on mobile.
- The actor selector now shows only owner and manager accounts, which are the meaningful global-activity actors for this view.

Limitations:

- The timeline still uses the existing paginated activity feed, so there is no separate advanced query builder yet.
- Lead, client, and actor filters are still powered by the shared searchable selectors rather than a dedicated typeahead library.

## Roadmap

- Kanban drag-and-drop status updates.
- User invite emails and password reset flow.
- Attachment previews and object-storage backend.
- Technician task views.
- Invoices and payments.
- Inventory and parts tracking.
- Per-user customer notification integrations.
- Production observability and audit exports.

## Author

Built as a full-stack portfolio project for a realistic service-business CRM workflow.
