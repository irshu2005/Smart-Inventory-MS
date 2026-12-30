# Smart Inventory backend

Spring Boot API for authentication, master data, and stock lots. A practical guide for setup, roles, and the current APIs is in [docs/USER_GUIDE.md](docs/USER_GUIDE.md).

Transfer and return APIs are not implemented. The database tables for them are reserved for later steps.

The API listens on port 8080. Local MySQL from Docker Compose is published on host port 3307 so it does not use an existing MySQL on 3306. The future React app is expected at `http://localhost:5173`. Those two origins are the same site (both `localhost`) and different origins, which matches the cookie and CORS settings below.

## Requirements

- Temurin JDK 25
- Maven 3.9+
- Docker, only when running MySQL locally

## Local startup

From `smart-inventory-backend`:

```powershell
docker compose up -d
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
Copy-Item .env.example .env
```

Edit `.env` before the first start:

- Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` to the Compose database. The Compose file reads `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, and `MYSQL_ROOT_PASSWORD`.
- Replace `APP_JWT_SECRET` with a random value that is standard Base64 and decodes to at least 32 bytes. The placeholder `replace-with-base64-key` is intentionally invalid and the application will not start until it is replaced.
- Set `APP_BOOTSTRAP_ADMIN_USERNAME` and `APP_BOOTSTRAP_ADMIN_PASSWORD` together for the first start only. The password must be 12 to 128 characters and must not match the username.

Then:

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
  $name, $value = $_.Split('=', 2)
  Set-Item -Path "Env:$name" -Value $value
}
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:JAVA_TOOL_OPTIONS = "-Duser.timezone=UTC"
mvn spring-boot:run
```

`http://localhost:8080/actuator/health` returns `{"groups":["liveness","readiness"],"status":"UP"}` without database details. With the `dev` profile, OpenAPI is available at `http://localhost:8080/swagger-ui.html`.

Stock lots are at `/api/v1/stock-lots`. Creating a lot writes one `RECEIPT`. A later quantity correction writes an `ADJUSTMENT` and does not change that receipt. See [docs/USER_GUIDE.md](docs/USER_GUIDE.md) for request fields, search filters, and which roles can write.

Run the JVM in UTC (`-Duser.timezone=UTC`). Lockout and refresh expiry are stored in `DATETIME` columns from the JVM clock. Changing the process time zone later shifts those values.

## Initial ADMIN account

On startup, if both `APP_BOOTSTRAP_ADMIN_USERNAME` and `APP_BOOTSTRAP_ADMIN_PASSWORD` are set and no `ADMIN` row exists, the application creates one active ADMIN with `must_change_password=true`. The password is hashed with Argon2id and is not written to the log. If an ADMIN already exists, bootstrap does nothing and does not reset that password. If only one of the two variables is set, or the password breaks the length or username rules, startup fails and the password is not included in the error.

While `must_change_password` is true, the account can call the password-change endpoint, logout, and the CSRF endpoint. Other protected routes return 403 until the password is changed. A successful change clears the flag, increments `token_version`, and revokes existing refresh sessions.

**Remove `APP_BOOTSTRAP_ADMIN_PASSWORD` from the environment after the first successful bootstrap.** Leaving it in the environment keeps the plaintext password available to the process and to anyone who can read the environment. Remove `APP_BOOTSTRAP_ADMIN_USERNAME` at the same time.

Confirm the account exists before you remove the variables. Sign in once, or query the database:

```sql
SELECT username, role, active, must_change_password
FROM app_user
WHERE role = 'ADMIN';
```

A row with the bootstrap username is enough. The password hash must not be copied out of the database. After the variables are removed, restart the API and confirm it still starts and the same ADMIN can sign in.

## Authentication

`POST /api/v1/auth/login` accepts JSON `username` and `password` and does not require a CSRF token. A successful response contains only `accessToken`. The refresh token is `Set-Cookie`: `refresh_token`, `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth`. `Secure` is off when `app.cookie-secure` is false (development and tests) and on in production.

The access token is a 15-minute HS256 JWT. It carries the user id (`sub`), role, and `ver` (the user's `token_version`). The API checks `ver`, the account's active flag, and `must_change_password` on each request. Changing the password, role, or active flag in a way that bumps `token_version` rejects tokens that were already issued. Role checks are enforced on the server.

`POST /api/v1/auth/refresh` and `POST /api/v1/auth/logout` require the CSRF cookie and `X-XSRF-TOKEN` header. `GET /api/v1/auth/csrf` issues that cookie. Requests that send `Authorization: Bearer ...` skip CSRF because a browser form cannot set that header. Login is the other CSRF exception.

## Refresh tokens and reuse detection

Refresh tokens are random 32-byte values. Only their SHA-256 hex hash is stored. Each login starts a family (`family_id`). Refresh rotates the token inside that family under a row lock: the presented token is marked used and a replacement is inserted.

If a used, revoked, or expired token is presented again, the service revokes every token in that family, including a replacement that was already issued, and returns 401. A stolen token that is replayed after the real client has rotated it therefore signs the whole family out.

The future React SPA must run a single in-flight refresh. Use one shared refresh promise for the whole application. Two simultaneous refreshes with the same cookie look like reuse: one succeeds and the other revokes the family, including the token just issued, and the user is signed out.

## Argon2 memory and concurrency

Password hashing uses Argon2id with a 16-byte salt, 32-byte hash, 128 MiB of memory (`memory-kib: 131072`), 2 iterations, and parallelism 1. The measured median on the development machine was about 277 ms. Bouncy Castle's Java implementation allocates that 128 MiB on the JVM heap for each hash or verify.

`app.argon2.max-concurrent` defaults to 2. A semaphore limits how many of those operations run at once, so two hashes need about 256 MiB of heap together. A caller that cannot acquire a permit within `app.argon2.acquire-timeout` (default 1 second) is rejected with HTTP 503. The default of 0 permits rejects immediately, which is only useful for tests.

Size the JVM heap to at least 1 GB (`-Xmx1g`) and the container to about 2 GB. That leaves room for the two Argon2 operations, the rest of the application, and ordinary request concurrency. Raising `max-concurrent` or `memory-kib` raises the heap requirement by about 128 MiB per extra simultaneous hash.

## Rate limiting and lockout

Login is limited per client IP and per username. Refresh is limited per client IP. Defaults are 20 logins per IP, 10 logins per username, and 30 refreshes per IP, each in a one-minute window. The limiter keeps at most `app.rate-limit.max-entries` keys (default 10000).

Only expired windows are removed. A full map does not evict an active key to admit a new one. A new username or IP is rejected with HTTP 429 while the map is full, so generating random usernames cannot push a real client's bucket out of memory. The tradeoff is that a full map also rejects legitimate new keys until something expires. This limiter is in-memory and applies only to one process. More than one API instance needs a shared limiter later.

Five failed passwords lock the account for 15 minutes. The response stays the generic `Invalid username or password`. The production username limit (10) is above the lockout threshold (5), so lockout can be reached. Unknown usernames still run a dummy Argon2 verify.

Account lockout is per username. An attacker who knows a username can lock that account. The generic error avoids telling the attacker whether the lockout happened. This does not stop a targeted lockout.

`X-Forwarded-For` is ignored unless the TCP peer is in `APP_TRUSTED_PROXIES`. A trusted proxy must overwrite that header. The API uses only the first hop when the peer is trusted.

## Environment variables

| Variable | Required | Purpose |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | yes | JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | yes | Database user |
| `SPRING_DATASOURCE_PASSWORD` | yes | Database password |
| `APP_JWT_SECRET` | yes | Standard Base64, at least 32 decoded bytes |
| `APP_CORS_ALLOWED_ORIGINS` | yes for browsers | Comma-separated origins. Dev default is `http://localhost:5173` |
| `SPRING_PROFILES_ACTIVE` | no | `dev` locally, `prod` in production |
| `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Compose only | Create the local database. Do not commit real values |
| `APP_BOOTSTRAP_ADMIN_USERNAME` | first boot only | Initial ADMIN username. Remove after bootstrap |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | first boot only | Initial ADMIN password. Remove after bootstrap |
| `APP_TRUSTED_PROXIES` | no | Comma-separated proxy IPs or CIDRs allowed to supply `X-Forwarded-For` |

Production sets `app.cookie-secure: true` and disables OpenAPI. Do not put secrets in profile YAML files.

## Tests

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
mvn verify
```

Tests start MySQL with Testcontainers. Docker must be running.

## Dependency scan

The last OWASP Dependency-Check 12.1.3 run used the local NVD cache. That cache was not a fresh NVD download: the update was skipped because a check had finished within the previous 240 minutes. An earlier refresh of the same cache failed to insert CVE-2026-6785 and CVE-2026-6786 because their reference URLs were longer than the cache column allows. Those two rows may still be absent. The run found no vulnerable dependencies in the report it produced, and that result is not a claim that a fresh NVD database was scanned. No vulnerability suppressions were added.

## Full-stack Modules (Steps 5-10)

In addition to Auth, Master Data, and Stock Lots, the backend now exposes:

- **Transfers** (`/api/v1/transfers`, `/api/v1/transfers/open-lines`): multi-line central-warehouse transfers to active branch offices (`ADMIN`, `STOREKEEPER` write; all roles read).
- **Item Returns** (`/api/v1/returns`): returns against open returnable transfer lines with per-line conditions `GOOD`, `NEEDS_REPAIR`, `UNREPAIRABLE`, `EXEMPTION`.
- **Stock Movements** (`/api/v1/stock-movements`): filtered, paged stock ledger history.
- **Excel Export** (`/api/v1/stock-lots/export`): Apache POI `.xlsx` export matching stock-lot filters.
- **Dashboard Report** (`/api/v1/reports/dashboard`): totals, on-hand value, condition counts, low-stock alerts, and recent movements.
- **Audit Log** (`/api/v1/audit-events`): `ADMIN`-only filtered, paged audit history.
- **User Management** (`/api/v1/users`): `ADMIN`-only create, role/active update, password reset, and unlock.

## Dev Seed Data (dev profile only)

Set `SPRING_PROFILES_ACTIVE=dev` and `APP_SEED_ENABLED=true` to idempotently seed sample users, masters, stock lots, a transfer, and a partial return on startup. Sample dev-only logins:

- `admin` / `AdminPass12345!` (`ADMIN`)
- `storekeeper` / `StorePass12345!` (`STOREKEEPER`)
- `auditor` / `AuditPass12345!` (`AUDITOR`)

## Running Full Stack with Docker Compose

From `smart-inventory-backend` (with `.env` populated):

```powershell
docker compose -f docker-compose.fullstack.yml up --build -d
```

Frontend: `http://localhost:5173` (proxies `/api` to backend). Backend: `http://localhost:8080`.

## Deployment Notes

- **Same-site deployment**: Refresh cookies use `SameSite=Strict`; serve frontend and backend on the same site (or behind the same reverse proxy) in production.
- **Single-instance rate limiter**: `InMemoryRateLimiter` is per-JVM and not shared across multiple replicas.
- **Memory sizing**: Argon2id uses 128 MiB per concurrent hash; allocate at least a ~2 GB container with `-Xmx1g`.
- **Timezone**: Always run the JVM with `-Duser.timezone=UTC`.
- See [docs/SECURITY.md](docs/SECURITY.md) for security controls and remaining risks.

### Follow-up endpoints

- `GET /api/v1/transfers` also accepts `lotName` and `status` (`OPEN` or `FULLY_RETURNED`), in addition to `requestNumber`, `branchOfficeId`, `fromDate`, and `toDate`.
- `GET /api/v1/transfers/{id}/movements`: movements of the transfer and of returns against its lines.
- `GET /api/v1/transfers/export` and `GET /api/v1/returns/export`: `.xlsx` using the same filters as the list endpoints (`ADMIN`, `STOREKEEPER`, `AUDITOR`).
- `POST /api/v1/users/{id}/activate` and `POST /api/v1/users/{id}/deactivate` (`ADMIN`).
- Category create/update accept optional `lowStockThreshold` (integer >= 0); category responses include it.
- Unknown paths return HTTP 404 with the safe error body.

The dev seed (dev profile with `APP_SEED_ENABLED=true`) creates 3 users, 7 categories, 9 vendors, 7 branch offices, 5 units, 42 lots across 2023-2026, 12 transfers, and returns covering all four conditions. Dev-only logins: `admin` / `AdminPass12345!`, `storekeeper` / `StorePass12345!`, `auditor` / `AuditPass12345!`. If the database already contains categories or lots from an earlier seed, business data is skipped; start from an empty database to get the full set.
