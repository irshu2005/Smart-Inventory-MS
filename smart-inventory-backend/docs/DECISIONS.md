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

## Stock invariant

For every stock lot, at all times:

`original_quantity + SUM(quantity_delta of ADJUSTMENT movements) = on_hand_quantity + out_on_transfer + repair_quantity + written_off_quantity + exempt_quantity`

where `out_on_transfer` is the sum of `transfer_line.outstanding_quantity` over all transfer lines of that lot.

- `original_quantity` is the quantity first received and never changes. A quantity correction before any transfer changes `on_hand_quantity` only and writes an `ADJUSTMENT` movement, which is why adjustments appear on the left-hand side.
- Creating a lot: `RECEIPT` sets `on_hand = original`; all other terms are 0.
- Transfer of q: `on_hand -= q`, line `outstanding = q`.
- Return of q: line `outstanding -= q`; `GOOD` adds q to `on_hand`, `NEEDS_REPAIR` to `repair_quantity`, `UNREPAIRABLE` to `written_off_quantity`, `EXEMPTION` to `exempt_quantity`.
- Quantity correction by delta d (allowed only before any transfer and before any condition activity): `on_hand += d`, adjustment sum `+= d`.

## Follow-up decisions

13. **Category low-stock threshold**: `lowStockThreshold` is an optional non-negative integer on category create/update and is returned in category responses. Omitted on create means 0; omitted on update keeps the stored value. The column already exists in V1, so no migration was needed. The dashboard low-stock list uses the lot `reorder_level` when set, otherwise the category threshold, and lists active lots with `on_hand <= threshold` when the threshold is above 0. Note: the existing `MasterDataRedTest` asserts that category JSON omits `lowStockThreshold` and that a supplied value is ignored; exposing the field conflicts with those assertions, and the tests were not changed.
14. **Returnable flag lock**: changing a category's `returnable` flag returns 409 once any transfer line exists for a lot of that category.
15. **Transfer status filter**: `OPEN` means at least one line still has outstanding quantity; `FULLY_RETURNED` means every line has outstanding quantity 0.
16. **Transfer and return Excel export**: `GET /api/v1/transfers/export` and `GET /api/v1/returns/export` use the same filters as their list endpoints, one row per line, at most 10,000 rows, with formula-character neutralization. All three roles, including `AUDITOR`, can export.
17. **Dev seed**: runs only with profile `dev` and `APP_SEED_ENABLED=true`, creates business data through the real services under the seeded admin identity, and skips business data when any category or lot already exists.
