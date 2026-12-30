# Security Notes

This document records the security controls implemented in the Smart Inventory Management System, what has **not** been reviewed, and the remaining risks. It is not a claim that the application is fully secure.

## Implemented Controls

- **Authentication & Sessions**:
  - Argon2id password hashing bounded by `Argon2Gate` concurrency semaphore to limit heap spikes.
  - 15-minute HS256 JWT access tokens via Spring `oauth2-resource-server`, kept in memory only on the frontend.
  - Rotating refresh tokens stored hashed in MySQL, delivered via `HttpOnly`, `SameSite=Strict` cookie (`Secure` in `prod`), with reuse detection and token-family revocation.
  - Double-submit CSRF protection (`XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header) for cookie-authenticated `/api/v1/auth/refresh` and `/api/v1/auth/logout`.
  - Account lockout (5 failed attempts / 15 minutes) and in-memory IP/username rate limiting on login and refresh.
  - `token_version` invalidates existing access tokens on password change, admin password reset, role change, or deactivation.
  - Forced `must_change_password` enforcement on both backend (`AccountStateFilter`) and frontend (`ProtectedRoute`).
- **Authorization**:
  - Method-level `@PreAuthorize` on every controller endpoint; `anyRequest().authenticated()` except `/actuator/health` and auth entrypoints.
  - Roles: `ADMIN` (full access including users, audit log, master writes), `STOREKEEPER` (stock lots, transfers, returns, read masters/reports), `AUDITOR` (read-only + export).
- **Data & Query Safety**:
  - JPA Specifications and parameterized JPQL only; no string-concatenated SQL.
  - Bean Validation on request DTOs; entities never exposed directly; password hashes never returned.
  - Deterministic ID-ordered `PESSIMISTIC_WRITE` locking on `stock_lot` and `transfer_line` rows during transfers and returns.
  - Apache POI Excel export neutralizes leading formula characters (`=`, `+`, `-`, `@`, tab, CR) and caps export size at 10,000 rows.
  - Safe `GlobalExceptionHandler` with opaque `referenceId` and no stack traces in responses.
  - Audit events record changed field names only (no sensitive values).
- **Production Profile & Containers**:
  - `prod` profile disables Swagger/OpenAPI, disables dev seed, enables HSTS and `Secure` cookies, and requires explicit CORS origins and env secrets.
  - Multi-stage Dockerfiles run both backend and frontend (Nginx unprivileged) as non-root users.

## What Was NOT Reviewed or Tested

- No penetration test, DAST scan, or formal security audit has been performed.
- No automated tests were added in this pass for Transfers, Returns, Stock Movements, Audit Log, Reports, Excel Export, User Management, Dev Seeder, or Frontend auth/UI flows.
- No fresh CVE/dependency scan was run after adding `org.apache.poi:poi-ooxml:5.4.1` and frontend npm packages.
- No TLS termination or reverse-proxy hardening was tested in a live production environment.

## Remaining Risks

- **Single-instance rate limiter**: `InMemoryRateLimiter` is per-JVM; horizontal scaling requires a shared store (e.g., Redis) or edge rate limiting.
- **Lockout DoS**: Knowing a valid username allows an attacker to trigger temporary 15-minute lockouts; admins can unlock via `POST /api/v1/users/{id}/unlock`.
- **Same-site requirement**: `SameSite=Strict` refresh cookies require frontend and backend to be served on the same site (or behind the same reverse proxy) in production.
- **Memory sizing**: Argon2id uses 128 MiB per concurrent hash; containers should be sized to at least 2 GB RAM with `-Xmx1g`.
- **Dashboard aggregation**: `ReportService.dashboard()` loads stock lots in memory to compute summary totals; for very large datasets (>100k lots), this should be replaced with database aggregate queries.
- **Trusted proxy config**: Misconfiguring `APP_TRUSTED_PROXIES` can allow `X-Forwarded-For` spoofing for rate limiting and audit IP logging.
