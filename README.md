# Home Repair Service Hub

Spring Boot REST API for connecting homeowners with local service providers: post repair requests, collect and compare quotes, book one provider atomically, upload photos, track job progress, and receive in-app notifications.

> [!NOTE]
> **Synthetic Git History Notice:** All project files in this repository were originally created on **December 22, 2026 (IST)**. The commit history on `main` uses simulated timestamps for the first two commits (`2026-12-20 14:43 IST` and `2026-12-21 20:09 IST`) for testing and demonstration purposes only; these timestamps do **not** represent actual historical development dates.

## Key Behavior

- **Auth & ownership**: Stateless JWT (`CUSTOMER`, `PROVIDER`) with role checks and service-layer ownership enforcement.
- **Address privacy**: `exactAddress` is excluded from `/api/requests/open` and returned only to the owning customer and the booked provider.
- **Single-booking rule**: Accepting a quote locks the `repair_requests` row (`PESSIMISTIC_WRITE`), creates the `Booking` (unique on `repair_request_id` and `quote_id`), copies `agreedPrice` / `agreedDate`, marks competing quotes `REJECTED`, and notifies the parties in one transaction. Concurrent acceptances return one `201` and `409 Conflict` for competing requests.
- **Status rules**: Requests move `OPEN` → `BOOKED` / `CANCELLED`. Quotes move `PENDING` → `ACCEPTED` / `REJECTED` / `WITHDRAWN` (one active `PENDING` quote per provider per request; closed requests reject new quotes). Bookings move `SCHEDULED` → `IN_PROGRESS` → `COMPLETED`.
- **Photos & errors**: Uploads accept JPEG, PNG, and WebP up to 5 MB (verified by MIME type and magic bytes), stored under UUID keys and served with `X-Content-Type-Options: nosniff`. Errors use a consistent `{ timestamp, status, error, message, path, fieldErrors }` JSON shape.

## Stack

Java 17 · Spring Boot 4.1.2 · Spring Security + JJWT 0.12.6 · Spring Data JPA · Flyway · PostgreSQL 16 (prod/Docker) · H2 (dev/tests) · Springdoc OpenAPI 3.3.0 · Docker · GitHub Actions

## Local Setup

The default `dev` profile runs with H2 in-memory, Flyway migrations, and seeded sample data — no external database needed:

```bash
# Windows PowerShell
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Health: `http://localhost:8080/actuator/health`

With Docker Compose (PostgreSQL 16):

```bash
docker compose up --build
```

Configure `POSTGRES_USER`, `POSTGRES_PASSWORD`, `JWT_SECRET`, and `APP_SEED_ENABLED` via environment variables.

## Sample Accounts (`dev` / `APP_SEED_ENABLED=true`)

Password for all demo accounts: `DemoPass123!`

| Role | Name | Email | Specialty / Area |
| --- | --- | --- | --- |
| `CUSTOMER` | Alice Johnson | `alice@example.com` | Homeowner |
| `PROVIDER` | Bob Smith | `bob@example.com` | `PLUMBING` / Downtown |
| `PROVIDER` | Carol Rivera | `carol@example.com` | `PLUMBING` / Downtown |
| `PROVIDER` | Dan Lee | `dan@example.com` | `ELECTRICAL` / Westside |

Seeds 2 open requests (*Leaking kitchen sink pipe* in `Downtown`, *Living room outlet flickering* in `Westside`), 2 competing plumbing quotes ($145.00 from Bob, $130.00 from Carol), and initial customer notifications.

## Endpoints

| Group | Method & Path | Access | Notes |
| --- | --- | --- | --- |
| Auth | `POST /api/auth/register` | Public | Register as `CUSTOMER` or `PROVIDER` |
| Auth | `POST /api/auth/login` | Public | Obtain JWT |
| Auth | `GET /api/auth/me` | Authenticated | Current user profile |
| Requests | `POST /api/requests` | `CUSTOMER` | Create request (JSON) |
| Requests | `POST /api/requests/with-photo` | `CUSTOMER` | Create request with optional `photo` part |
| Requests | `POST /api/requests/{id}/photo` | Owner | Upload or replace photo |
| Requests | `GET /api/requests/{id}/photo` | Owner / `PROVIDER` | Download photo |
| Requests | `GET /api/requests/mine` | `CUSTOMER` | Own requests (includes `exactAddress`) |
| Requests | `GET /api/requests/open` | `PROVIDER` | Filter by `category`, `area`, `dateFrom`, `dateTo` (address hidden) |
| Requests | `GET /api/requests/{id}` | Owner / `PROVIDER` | `exactAddress` visible only to owner and booked provider |
| Requests | `POST /api/requests/{id}/cancel` | Owner | Cancel `OPEN` request and close pending quotes |
| Quotes | `POST /api/requests/{requestId}/quotes` | `PROVIDER` | One active quote per request |
| Quotes | `GET /api/requests/{requestId}/quotes` | Owner | Compare quotes (sorted by price, date) |
| Quotes | `POST /api/requests/{requestId}/quotes/{quoteId}/accept` | Owner | Atomic booking + close competing quotes (`201` / `409`) |
| Quotes | `GET /api/quotes/mine` | `PROVIDER` | Own submitted quotes |
| Quotes | `GET /api/quotes/{quoteId}` | Author / Owner | Single quote details |
| Quotes | `POST /api/quotes/{quoteId}/withdraw` | Author | Withdraw `PENDING` quote |
| Bookings | `GET /api/bookings/mine` | Authenticated | Own bookings |
| Bookings | `GET /api/bookings/{id}` | Customer / Booked provider | Booking details with `exactAddress` |
| Bookings | `POST /api/bookings/{id}/start` | Booked provider | `SCHEDULED` → `IN_PROGRESS` |
| Bookings | `POST /api/bookings/{id}/complete` | Booked provider | `IN_PROGRESS` → `COMPLETED` |
| Notifications | `GET /api/notifications` | Authenticated | Paginated (`?unreadOnly=true`) |
| Notifications | `GET /api/notifications/unread-count` | Authenticated | Unread count |
| Notifications | `PATCH /api/notifications/{id}/read` | Recipient | Mark one read |
| Notifications | `POST /api/notifications/read-all` | Authenticated | Mark all read |

## Tests

```bash
# Windows PowerShell
.\mvnw.cmd test

# macOS / Linux
./mvnw test
```

- `AuthIntegrationTest` — register, login, `/me`, duplicate email (`409`), invalid creds/JWT (`401`), validation errors (`400`).
- `RepairWorkflowIntegrationTest` — end-to-end plumbing flow, filtering, withdraw/re-quote, closing competing quotes, late quote rejection (`409`), address privacy, transitions, notifications, cancellation.
- `ConcurrentQuoteAcceptanceIntegrationTest` — two simultaneous HTTP acceptances (`CountDownLatch` + `ExecutorService`) asserting one `201`, one `409`, one `Booking`, losing provider blocked from `exactAddress` and `403` on booking endpoints.
- `PhotoUploadIntegrationTest` — multipart upload, download headers, spoofed-bytes and MIME rejection, ownership checks.
- `SecurityAndPrivacyIntegrationTest` — role restrictions, cross-user ownership, `/actuator/health`, `/v3/api-docs`.

## Postman Demo

Import [postman/home-repair-service-hub.postman_collection.json](postman/home-repair-service-hub.postman_collection.json) with the app running (`APP_SEED_ENABLED=true`) and run the three folders in order:
1. **1. Auth (Demo Accounts)** — logs in Alice, Bob, and Carol and saves JWTs.
2. **2. End-to-End Plumbing Demo** — posts a plumbing job, verifies address is hidden in browse feed, submits two quotes, accepts Carol's, starts and completes the job, checks notifications.
3. **3. Conflict & Privacy Checks** — verifies competing accept returns `409`, Bob cannot see the address or access the booking (`403`), and late quotes return `409`.
