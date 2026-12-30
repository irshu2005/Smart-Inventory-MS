# Approved decisions

These decisions are approved for the Smart Inventory rebuild. Do not change them during implementation without a new explicit decision.

1. Fresh database: the application uses a new `smart_inventory` database. Do not import or modify the old `mydb` database.
2. Return conditions are separate: `GOOD`, `NEEDS_REPAIR`, `UNREPAIRABLE`, and `EXEMPTION`.
3. No separate branch stock management in v1. Transfers reduce central warehouse stock only. Branch offices do not hold stock.
4. Calendar year only. Do not add Nepali fiscal-year logic.
5. Spring MVC, not WebFlux.
6. The access token stays in memory on the client. The refresh token is sent only in an HttpOnly cookie. Do not store either token in `localStorage` or `sessionStorage`.

## Additional decisions (Steps 5–10)

7. **Concurrency locking**: Transfers lock `stock_lot` rows in ascending ID order with `PESSIMISTIC_WRITE`; returns lock `transfer_line` rows then `stock_lot` rows in ascending ID order to prevent lost updates and deadlocks.
8. **Duplicate lot lines in transfers vs returns**: A single transfer rejects duplicate `stockLotId` entries (HTTP 400) for clarity. A single return allows multiple lines against the same `transferLineId` with different `ReturnCondition`s (e.g., partial `GOOD` + partial `NEEDS_REPAIR`), validating that the sum does not exceed `outstanding_quantity`.
9. **Excel export**: Uses Apache POI `poi-ooxml` 5.4.1 (`SXSSFWorkbook`), caps output at 10,000 rows, and prefixes leading formula characters (`=`, `+`, `-`, `@`, tab, CR) with `'` to mitigate spreadsheet formula injection.
10. **Dev seed data**: Opt-in only via `SPRING_PROFILES_ACTIVE=dev` AND `APP_SEED_ENABLED=true`; explicitly disabled in `application-prod.yml`.
11. **Frontend refresh serialization**: Concurrent 401 responses share a single in-flight `refreshAccessToken()` promise so parallel refreshes never trigger refresh-token reuse detection.
12. **Container deployment**: Multi-stage non-root Dockerfiles for backend (Temurin 25 JRE, `-Duser.timezone=UTC -Xmx1g`) and frontend (`nginxinc/nginx-unprivileged`, proxying `/api` to backend for same-origin cookies).
