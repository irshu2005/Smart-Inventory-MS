# Smart Inventory Management System — User Guide

This guide is for someone using the backend for the first time. It describes the application that is implemented today. Transfer and return workflows are stored in the database for later steps and are not available as APIs.

## A. Project overview

The Smart Inventory Management System records the central warehouse: who may sign in, the master lists those people maintain, and each purchase lot of stock.

A stock lot is one purchase, not a reusable product master. The lot has a name, a category, a vendor, a unit, a purchase order, a purchase date, a rate, and the category’s attribute values. The server keeps the purchased quantity and the current balances.

The backend is a Spring Boot HTTP API. There is no web interface in this repository. A future browser application is expected at `http://localhost:5173`. The API listens on `http://localhost:8080`.

### Architecture

- Clients send JSON to `/api/v1/...`.
- Spring Security checks the access token and the role on each protected route.
- Services apply the business rules and return data transfer objects. Entity objects are not used as request or response bodies.
- Spring Data JPA reads and writes MySQL. Hibernate validates the schema and does not create or alter tables.
- Flyway applies versioned SQL migrations at startup.
- Audit rows record which fields changed. They store field names, not the values that were entered.

### Technologies

- Java 25 (Temurin) and Maven
- Spring Boot 4, Spring MVC, Spring Security, Spring Data JPA
- Hibernate ORM with `ddl-auto=validate`
- Flyway and MySQL 8.4
- Argon2id password hashes (Bouncy Castle)
- HS256 access tokens (Nimbus)
- Docker Compose for the local database
- Testcontainers for automated tests

### Backend components

| Package | Responsibility |
| --- | --- |
| `identity` | Users, login, refresh tokens, password change, JWT checks |
| `master` | Categories, vendors, branch offices, and units |
| `inventory` | Stock lots, lot attributes, and stock movements |
| `audit` | Audit events |
| `reporting` | Reserved package. No report API is implemented |

## B. Setup requirements

Install:

- Temurin JDK 25. The development machine uses `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`.
- Maven 3.9 or newer.
- Docker Desktop, for the local MySQL container and for tests.
- MySQL is provided by the `mysql:8` image (MySQL 8.4). You do not need a separate MySQL installation. The Compose database is published on host port **3307** so it does not use a MySQL server already listening on 3306.

### Environment variables

Copy the example file and edit the copy. Never commit `.env`, and never put a real password into `.env.example`.

```powershell
cd smart-inventory-backend
Copy-Item .env.example .env
```

`.env.example` names every variable. Replace the placeholders:

| Variable | Purpose |
| --- | --- |
| `MYSQL_ROOT_PASSWORD` | Root password for the Compose container |
| `MYSQL_DATABASE` | Database name. The example uses `smart_inventory` |
| `MYSQL_USER` | Application database user. The example uses `smart_inventory` |
| `MYSQL_PASSWORD` | Password for that user. Use the same value as `SPRING_DATASOURCE_PASSWORD` |
| `SPRING_DATASOURCE_URL` | JDBC URL. The example points at `localhost:3307` and database `smart_inventory` |
| `SPRING_DATASOURCE_USERNAME` | Must match `MYSQL_USER` |
| `SPRING_DATASOURCE_PASSWORD` | Must match `MYSQL_PASSWORD` |
| `APP_JWT_SECRET` | Standard Base64 that decodes to at least 32 bytes. The placeholder does not start the application |
| `APP_CORS_ALLOWED_ORIGINS` | Browser origins. The example allows `http://localhost:5173` |
| `APP_BOOTSTRAP_ADMIN_USERNAME` | Optional. First administrator username. Remove after the account exists |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | Optional. First administrator password, 12 to 128 characters, and not the same as the username. Remove after bootstrap |
| `APP_TRUSTED_PROXIES` | Optional. Leave empty in local development. `X-Forwarded-For` is ignored unless the TCP peer is listed here |

`SPRING_PROFILES_ACTIVE=dev` is already in the example file.

### Start the database

From `smart-inventory-backend`, with `.env` present:

```powershell
docker compose up -d
```

Wait until the container is healthy:

```powershell
docker compose ps
```

Flyway runs when the Spring Boot application starts. You do not run a separate migration command for normal local use.

## C. Installation and startup

These commands were used against this project on Windows PowerShell.

```powershell
git clone https://github.com/irshu2005/Smart-Inventory-MS.git
cd Smart-Inventory-MS
git checkout main
cd smart-inventory-backend
Copy-Item .env.example .env
```

Edit `.env` as described above, then:

```powershell
docker compose up -d
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
  $name, $value = $_.Split('=', 2)
  Set-Item -Path "Env:$name" -Value $value
}
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:JAVA_TOOL_OPTIONS = "-Duser.timezone=UTC"
mvn spring-boot:run
```

Run the JVM in UTC. Lockout times and refresh expiry are stored in `DATETIME` columns from the JVM clock.

When startup finishes, the health check returns only the status:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

The verified response is `{"groups":["liveness","readiness"],"status":"UP"}`. It does not include database details.

With the `dev` profile, OpenAPI is at `http://localhost:8080/swagger-ui.html`. The `prod` profile turns OpenAPI off and sets the refresh cookie `Secure` flag.

### Run tests

Docker must be running. Tests start their own MySQL containers. They do not use the Compose database or the passwords in `.env`.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
mvn verify
```

### Stop safely

Stop the application with Ctrl+C in the terminal that is running `mvn spring-boot:run`. Then stop the database without deleting its data:

```powershell
docker compose stop
```

`docker compose down` stops and removes the container but keeps the named volume `smart_inventory_data`. Do not add `-v` unless you intend to delete the local database.

## D. Authentication and security

### Bootstrap administrator

On startup, if both `APP_BOOTSTRAP_ADMIN_USERNAME` and `APP_BOOTSTRAP_ADMIN_PASSWORD` are set and no `ADMIN` user exists, the application creates one active administrator with `must_change_password=true`. The password is hashed and is not written to the log. If an administrator already exists, bootstrap does nothing and does not reset that password. If only one of the two variables is set, or the password is shorter than 12 characters, longer than 128, or equal to the username ignoring case, startup fails. The failure text does not include the password.

After the account exists, remove both bootstrap variables from `.env` and from the process environment, then restart.

You can confirm the account without reading the password hash:

```sql
SELECT username, role, active, must_change_password
FROM app_user
WHERE role = 'ADMIN';
```

### Login

`POST /api/v1/auth/login` does not require a CSRF token.

```json
{
  "username": "the-admin-username",
  "password": "the-current-password"
}
```

A successful response is HTTP 200 and a body with only `accessToken`. The refresh token is a `Set-Cookie` header:

- name `refresh_token`
- `HttpOnly`
- `SameSite=Strict`
- `Path=/api/v1/auth`
- `Secure` is off when `app.cookie-secure` is false (development and tests) and on in production

The access token lasts 15 minutes. It carries the user id (`sub`), the role, and `ver` (the user’s `token_version`). Keep the access token in memory. Do not store it in `localStorage` or `sessionStorage`.

A wrong username or password returns HTTP 401 and `Invalid username or password`. The same message is used when the account is locked. Five failed passwords lock the account for 15 minutes. Unknown usernames still run a dummy password hash so the timing does not reveal whether the username exists.

### Calls that need the access token

Send `Authorization: Bearer <accessToken>`. A request with that header does not need a CSRF token, because a browser form cannot set `Authorization`.

### Refresh

`GET /api/v1/auth/csrf` sets a readable `XSRF-TOKEN` cookie. `POST /api/v1/auth/refresh` and `POST /api/v1/auth/logout` require that cookie and the same value in the `X-XSRF-TOKEN` header, plus the `refresh_token` cookie.

Refresh rotates the token. Only the SHA-256 hash is stored. Presenting a used, revoked, or expired refresh token revokes the whole token family and returns HTTP 401. The browser application must run one refresh at a time. Two overlapping refreshes with the same cookie look like reuse and sign the user out.

### Logout

`POST /api/v1/auth/logout` revokes the presented refresh token and clears the cookie. The response is HTTP 204.

### Password change

`POST /api/v1/auth/change-password` requires a valid access token.

```json
{
  "currentPassword": "the-current-password",
  "newPassword": "a-different-password-12"
}
```

The new password must be 12 to 128 characters and must not match the username, ignoring case. A wrong current password returns HTTP 401 and `Invalid username or password`. Success is HTTP 200 with an empty body. The change clears `must_change_password`, increments `token_version`, and revokes existing refresh sessions. The access token that was used for the change stops working. Sign in again.

### Password-change requirement

While `must_change_password` is true, the account can call password change, logout, and the CSRF endpoint. Other protected routes return HTTP 403 until the password is changed.

`GET /api/v1/auth/me` returns `id`, `username`, `role`, `active`, and `mustChangePassword`.

### Roles

| Role | Master data reads | Master data writes | Stock lot reads | Stock lot writes |
| --- | --- | --- | --- | --- |
| `ADMIN` | Yes | Yes | Yes | Yes |
| `STOREKEEPER` | Yes | No | Yes | Yes |
| `AUDITOR` | Yes | No | Yes | No |

Master data writes are category, vendor, branch office, and unit create, update, deactivate, and activate. Stock lot writes are create and edit.

### Common authentication errors

| HTTP | Message | Typical cause |
| --- | --- | --- |
| 400 | The request is invalid | Missing JSON fields, or a password outside the length limits on login |
| 401 | Authentication is required | No token, expired token, token whose `ver` no longer matches, or a refresh without a valid cookie |
| 401 | Invalid username or password | Wrong password, locked account, unknown user, or wrong current password |
| 403 | You do not have access to this resource | The role cannot call this route, or the password must be changed first |
| 429 | Too many requests | Login or refresh rate limit, or the in-memory limiter is full |
| 503 | Service unavailable | The Argon2 concurrency gate could not acquire a permit in time |

Error bodies look like this. `referenceId` is a random id for the log line. The log does not include the password or the token.

```json
{
  "timestamp": "2026-11-29T07:00:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Authentication is required",
  "path": "/api/v1/stock-lots",
  "referenceId": "00000000-0000-0000-0000-000000000000"
}
```

`X-Forwarded-For` is ignored unless the direct TCP peer is in `APP_TRUSTED_PROXIES`. A trusted proxy must overwrite that header. The API then uses only the first hop.

## E. Master data management

Successful create, update, deactivate, and activate responses are HTTP 200 and return the saved record. A missing id returns HTTP 404 with message `The request is invalid`. Validation failures return HTTP 400 with the same message. Conflicts return HTTP 409 with `The request conflicts with existing data`.

List endpoints use `page` (default 0), `size` (default 20, maximum 100), and `sort`. Supported sort fields are `name` and `id`. The default is `name` ascending. `sort=name,desc` is descending. An unknown field, a bad direction, a negative page, or a size outside 1–100 returns HTTP 400.

`active` is optional. Omit it or pass `true` to list active rows. Pass `false` to list inactive rows. There is no single call that returns both.

Active names are unique without regard to case. Inactive rows may share a name with each other. Activating a row fails with HTTP 409 if another active row already has that name. Updating an inactive row returns HTTP 409. Reactivate it with `POST /{id}/activate` first.

Whitespace-only optional text is stored as null. Names are trimmed.

Audit details for master data are JSON arrays of field names such as `["name","returnable","attributes"]`. Values are not stored.

### Categories

Routes under `/api/v1/categories`. Reads: any signed-in role. Writes: `ADMIN` only.

Create body:

```json
{
  "name": "Paper",
  "returnable": true,
  "attributes": ["Size", "Color"]
}
```

Example response:

```json
{
  "id": 1,
  "name": "Paper",
  "returnable": true,
  "active": true,
  "attributes": ["Size", "Color"]
}
```

Rules:

- `name` is required, trimmed, and at most 150 characters.
- `returnable` is required.
- `attributes` is a required array of labels. Positions are the array order, starting at 1. One to ten labels. Each label is trimmed and at most 120 characters. Blank labels and gaps are rejected.
- A category that already has a stock lot cannot have its attribute labels changed. Name and `returnable` can still change. Deleting or reordering labels is a change and returns HTTP 409.
- Deactivate with `POST /api/v1/categories/{id}/deactivate`. Activate with `POST /api/v1/categories/{id}/activate`. Deactivation is allowed even when stock lots still reference the category. New stock lots cannot use an inactive category.

`low_stock_threshold` is stored as 0 and is not part of the JSON.

### Vendors

Routes under `/api/v1/vendors`. Same roles as categories.

```json
{
  "name": "Himal Paper Supply",
  "address": "Kalimati",
  "phone": "01-4000000"
}
```

Response fields: `id`, `name`, `address`, `phone`, `active`. Name is required and at most 150 characters. Address is optional and at most 500 characters. Phone is optional and at most 32 characters.

### Branch offices

Routes under `/api/v1/branch-offices`. Same roles as categories. Branch offices are not stored on a stock lot. They exist so a later transfer step can name a destination.

```json
{
  "name": "Pokhara Office",
  "address": "Lakeside",
  "district": "Kaski",
  "phone": "061-500000"
}
```

Response fields: `id`, `name`, `address`, `district`, `phone`, `active`. Name is required and at most 150 characters. Address is at most 500, district at most 120, and phone at most 32. Address, district, and phone are optional.

### Units

Routes under `/api/v1/units`. Same roles as categories.

```json
{
  "name": "Ream"
}
```

Response fields: `id`, `name`, `active`. Name is required and at most 150 characters.

## F. Inventory and stock lots

Routes are under `/api/v1/stock-lots`.

| Action | ADMIN | STOREKEEPER | AUDITOR | No token |
| --- | --- | --- | --- | --- |
| List and get | 200 | 200 | 200 | 401 |
| Create and edit | 200 | 200 | 403 | 401 |

A missing lot returns HTTP 404 and `The request is invalid`. There is no activate or deactivate route for a stock lot. Creation sets `active` to true and leaves it there.

The client cannot set `originalQuantity`, `onHandQuantity`, `repairQuantity`, `writtenOffQuantity`, `exemptQuantity`, or `active`. Extra JSON properties are ignored.

### Create a purchase lot

`POST /api/v1/stock-lots`

Required: `name`, `categoryId`, `vendorId`, `unitId`, `purchaseOrderNo`, `purchaseDate`, `quantity`, `rate`, `attributes`.

Optional: `rackNo`, `partsNumber`, `serialNumber`.

```json
{
  "name": "A4 copier paper",
  "categoryId": 1,
  "vendorId": 1,
  "unitId": 1,
  "purchaseOrderNo": "PO-2026-014",
  "purchaseDate": "2026-11-01",
  "quantity": 10,
  "rate": 450.00,
  "rackNo": "a-12",
  "partsNumber": null,
  "serialNumber": null,
  "attributes": [
    { "position": 1, "value": "A4" },
    { "position": 2, "value": "White" }
  ]
}
```

Example response (HTTP 200):

```json
{
  "id": 15,
  "name": "A4 copier paper",
  "categoryId": 1,
  "categoryName": "Paper",
  "vendorId": 1,
  "vendorName": "Himal Paper Supply",
  "unitId": 1,
  "unitName": "Ream",
  "purchaseOrderNo": "PO-2026-014",
  "purchaseDate": "2026-11-01",
  "rackNo": "A-12",
  "partsNumber": null,
  "serialNumber": null,
  "rate": 450.00,
  "originalQuantity": 10,
  "onHandQuantity": 10,
  "repairQuantity": 0,
  "writtenOffQuantity": 0,
  "exemptQuantity": 0,
  "active": true,
  "attributes": [
    { "position": 1, "label": "Size", "value": "A4" },
    { "position": 2, "label": "Color", "value": "White" }
  ]
}
```

On creation the server sets:

- `originalQuantity` and `onHandQuantity` to the requested quantity
- `repairQuantity`, `writtenOffQuantity`, and `exemptQuantity` to 0
- `active` to true

It also inserts one `RECEIPT` movement: `quantity_delta` is the purchase quantity, the other deltas are 0, `document_type` is `STOCK_LOT`, `document_id` is the new lot id, and `note` is null. The lot, its attributes, the receipt, and the audit event are one database transaction. If any part fails, nothing is kept.

Validation:

- Name: trimmed, 1–200 characters.
- Purchase order number: trimmed, 1–64 characters.
- Rack, parts number, and serial number: at most 64 characters. A value that is only whitespace is stored as null. The rack is stored in uppercase.
- Quantity on create: integer greater than or equal to 1.
- Rate: zero or positive, at most 2 decimal places, and at most 12 digits before the decimal point (`DECIMAL(14,2)`).
- Purchase date: required, and not after today. Today is allowed.
- Category, vendor, and unit must exist and be active. An unknown id is HTTP 404. An inactive master is HTTP 409. The API never reactivates a master by itself.

### Category attributes on a lot

Send objects with `position` and `value`. Do not send a plain array of strings.

- Positions start at 1 and match the category’s labels exactly.
- Every category position must be present. Unknown or duplicate positions are rejected. Gaps are rejected.
- Each value is at most 255 characters. A blank value is stored as an empty string after trimming.
- The response repeats `position`, the current category label, and the stored value.

Changing the category’s labels is blocked once any stock lot uses that category. Stock-lot editing cannot change `categoryId`. Sending a different category id returns HTTP 409 and changes nothing, including when that id does not exist.

### Edit a stock lot

`PUT /api/v1/stock-lots/{id}` uses the same request body as create and returns HTTP 200 with the lot.

Before any transfer, these fields may change:

- name, purchase order number, purchase date, rate
- rack, parts number, serial number
- vendor and unit, but only to an active master
- attribute values
- quantity, using the correction rules below

`categoryId` is never editable. Sending the current category id is fine. Sending a different one returns HTTP 409.

If the vendor or unit id is unchanged, the edit is accepted even when that master was deactivated later. A new id must refer to an active master.

An unchanged request does not write an audit event and does not change `updated_at`.

### Quantity correction

`quantity` in an edit is the desired on-hand total, not an amount to add.

`adjustmentDelta = requestedQuantity - currentOnHandQuantity`

- If the delta is 0, the balance is unchanged and no `ADJUSTMENT` movement is written. The audit event does not mention `quantity`.
- If the delta is not 0, `originalQuantity` stays at the purchased quantity, `onHandQuantity` becomes the requested quantity, and one `ADJUSTMENT` movement is inserted with `quantity_delta` equal to the delta. The other movement deltas stay 0. The original `RECEIPT` is never updated.
- A corrected quantity of 0 is allowed. The lot remains in the database and in normal search results. `available=true` excludes it. It cannot be selected for a future transfer while on-hand is 0.
- A negative quantity is rejected with HTTP 400, so on-hand cannot become negative.
- Further corrections are allowed before a transfer. Each one uses the current on-hand quantity.
- After a transfer line exists for the lot, or a `TRANSFER_OUT` movement exists, a quantity change returns HTTP 409.
- A quantity change also returns HTTP 409 when repair, written-off, or exempt balances are not zero, or when a movement has a non-zero repair, written-off, or exempt delta, or when the movement type is `RETURN_REPAIR`, `WRITE_OFF`, or `EXEMPTION`.

Example: a lot was received as 10. An edit with `"quantity": 7` leaves `originalQuantity` at 10, sets `onHandQuantity` to 7, and adds an adjustment of -3. A later edit with `"quantity": 0` adds an adjustment of -7. The receipt row still shows +10.

### Editing after a transfer

Once a transfer exists, only descriptive corrections are accepted:

- name
- rack number
- parts number
- serial number

These stay locked: category, vendor, unit, purchase order number, purchase date, rate, quantity, and attribute values. Sending a different value for a locked field returns HTTP 409 and changes nothing. Sending the current value does not cause an error. Historical transfer rows are not modified.

This step does not provide an API that creates a transfer. The lock is enforced when a `transfer_line` or a `TRANSFER_OUT` movement already exists.

### Search

`GET /api/v1/stock-lots`

| Query | Behavior |
| --- | --- |
| `page` | Default 0. Negative is HTTP 400 |
| `size` | Default 20. Must be 1–100 |
| `sort` | Default `purchaseDate` descending. Allowed fields: `name`, `id`, `purchaseDate`. `sort=name` is ascending. `sort=name,desc` is descending. Unknown fields and directions are HTTP 400 |
| `name` | Case-insensitive contains |
| `categoryId` | Exact category |
| `vendorId` | Exact vendor |
| `year` | Calendar year of `purchaseDate`, from 1 through 9999 |
| `purchaseFrom`, `purchaseTo` | Inclusive dates (`YYYY-MM-DD`). `purchaseFrom` after `purchaseTo` is HTTP 400 |
| `rackNo` | Exact match after trim and uppercase |
| `available` | `true` returns only lots with on-hand quantity greater than 0. Omit it, or pass `false`, to include zero-quantity lots |

Filters run in the database. Results are a page:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

`GET /api/v1/stock-lots/{id}` returns a zero-quantity lot. There is no transfer-selection API in this step.

### Stock error summary

| Situation | HTTP | Message |
| --- | --- | --- |
| Bad JSON, length, number, date, sort, or page | 400 | The request is invalid |
| Unknown stock lot, category, vendor, or unit | 404 | The request is invalid |
| Inactive master, category change, locked field, or illegal quantity correction | 409 | The request conflicts with existing data |
| Auditor tries to create or edit | 403 | You do not have access to this resource |
| No token | 401 | Authentication is required |

## G. Database structure

Flyway versions V1, V2, and V3 create this schema. Step 4 did not add a migration. Foreign keys use `ON DELETE RESTRICT`.

### Implemented and in use

| Table | What it stores |
| --- | --- |
| `app_user` | Username, Argon2 hash, role (`ADMIN`, `STOREKEEPER`, `AUDITOR`), active flag, failed-attempt count, lockout time, `token_version`, `must_change_password` |
| `refresh_token` | Hash of the refresh token, family id, expiry, used time, and revoked time. The raw token is not stored |
| `category` | Name, returnable flag, `low_stock_threshold` (kept at 0), active flag. V3 adds a generated `active_name` so only one active row can use a name |
| `category_attribute` | Ordered label for a category (`position`, `label`) |
| `vendor` | Name, optional address and phone, active flag, and the same active-name rule |
| `branch_office` | Name, optional address, district, and phone, active flag, and the same active-name rule |
| `unit` | Name, active flag, and the same active-name rule |
| `stock_lot` | One purchase lot, its master-data ids, purchase fields, rate, and the five quantity columns. `reorder_level` exists and stays null because the API does not expose it |
| `stock_lot_attribute` | Position and value for one lot. It does not have a foreign key to `category_attribute`. The service checks positions against the category when the lot is saved |
| `stock_movement` | Ledger rows. This step writes `RECEIPT` and `ADJUSTMENT` only. `document_type` is `STOCK_LOT` and `document_id` is the lot id. `note` is null |
| `audit_event` | Actor, action, entity type, entity id, time, client IP, and a JSON array of field names |

V2 adds `token_version` and `must_change_password` on `app_user`, and `family_id` plus `used_at` on `refresh_token`.

### Reserved for later steps

These tables exist. No API writes them as part of the current features. Tests may insert a transfer line only to prove that editing locks purchase history.

| Table | Reserved meaning |
| --- | --- |
| `transfer` | A request to send stock to a branch office. Not implemented |
| `transfer_line` | One lot on that request, with quantity, rate, outstanding quantity, and status `OPEN` or `CLOSED`. Not implemented |
| `item_return` | A return document. Not implemented |
| `item_return_line` | A returned quantity and a condition of `GOOD`, `NEEDS_REPAIR`, `UNREPAIRABLE`, or `EXEMPTION`. Not implemented |

`stock_movement.movement_type` also allows `TRANSFER_OUT`, `RETURN_GOOD`, `RETURN_REPAIR`, `WRITE_OFF`, and `EXEMPTION`. The stock-lot API does not create those rows. If such a row is already present, quantity correction is rejected.

There is no branch-level stock balance. A future transfer reduces the central warehouse only.

## H. API reference

All paths are under `http://localhost:8080`. Protected routes need `Authorization: Bearer <accessToken>` unless noted. Success for create and update is HTTP 200, not 201.

### Authentication

| Method | Path | Role | Purpose | Success |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/auth/login` | Public | Sign in. Body: `username`, `password` | 200 and `accessToken`. Sets `refresh_token` |
| GET | `/api/v1/auth/csrf` | Public | Issue the CSRF cookie | 200 |
| POST | `/api/v1/auth/refresh` | Refresh cookie plus CSRF | Rotate the refresh token and return a new access token | 200 |
| POST | `/api/v1/auth/logout` | Refresh cookie plus CSRF | Revoke the refresh token | 204 |
| GET | `/api/v1/auth/me` | Any signed-in user | Current user | 200 |
| POST | `/api/v1/auth/change-password` | Any signed-in user, including one who must change the password | Body: `currentPassword`, `newPassword` | 200 |

### Health

| Method | Path | Role | Purpose | Success |
| --- | --- | --- | --- | --- |
| GET | `/actuator/health` | Public | Process status only | 200 and `{"status":"UP"}` |

### Categories, vendors, branch offices, units

Replace `{collection}` with `categories`, `vendors`, `branch-offices`, or `units`.

| Method | Path | Role | Purpose | Success |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/{collection}` | ADMIN, STOREKEEPER, AUDITOR | Page of rows. Query: `page`, `size`, `sort`, `active` | 200 |
| GET | `/api/v1/{collection}/{id}` | ADMIN, STOREKEEPER, AUDITOR | One row, including an inactive row | 200 |
| POST | `/api/v1/{collection}` | ADMIN | Create | 200 |
| PUT | `/api/v1/{collection}/{id}` | ADMIN | Update an active row | 200 |
| POST | `/api/v1/{collection}/{id}/deactivate` | ADMIN | Deactivate | 200 |
| POST | `/api/v1/{collection}/{id}/activate` | ADMIN | Activate | 200 |

Common errors: 400 invalid body or paging, 401 missing token, 403 wrong role or password change required, 404 unknown id, 409 duplicate active name, inactive update, or a category attribute change while stock lots exist.

### Stock lots

| Method | Path | Role | Purpose | Success |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/stock-lots` | ADMIN, STOREKEEPER, AUDITOR | Search and page. See section F | 200 |
| GET | `/api/v1/stock-lots/{id}` | ADMIN, STOREKEEPER, AUDITOR | One lot, including on-hand quantity 0 | 200 |
| POST | `/api/v1/stock-lots` | ADMIN, STOREKEEPER | Create a purchase lot and its receipt | 200 |
| PUT | `/api/v1/stock-lots/{id}` | ADMIN, STOREKEEPER | Edit, including a quantity correction when the rules allow it | 200 |

Request fields for create and edit: `name`, `categoryId`, `vendorId`, `unitId`, `purchaseOrderNo`, `purchaseDate`, `quantity`, `rate`, `attributes` (`position`, `value`), and optional `rackNo`, `partsNumber`, `serialNumber`.

List query fields: `page`, `size`, `sort`, `name`, `categoryId`, `vendorId`, `year`, `purchaseFrom`, `purchaseTo`, `rackNo`, `available`.

Common errors: 400 validation or paging, 401 no token, 403 auditor write or password change required, 404 unknown lot or unknown master, 409 inactive master or a locked edit.

Transfer and return URLs are not part of this API.

## I. Troubleshooting

**Docker is not running.** `docker compose up` and `mvn verify` fail because Testcontainers and Compose need the Docker engine. Start Docker Desktop and wait until `docker info` prints a server version.

**MySQL connection failures.** Confirm the container is healthy with `docker compose ps`. The host port is 3307. `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` must match `MYSQL_DATABASE`, `MYSQL_USER`, and `MYSQL_PASSWORD` in the same `.env`. If the container was first created with different passwords, the existing volume still has the old passwords. Use the original values, or remove the volume only when you can discard the local data.

**Port 8080 is in use.** Stop the other process, or the previous `spring-boot:run`, before starting again. Port 3307 belongs to the Compose MySQL. Do not point this project at a server on 3306.

**The application exits during JWT configuration.** `APP_JWT_SECRET` must be standard Base64 and must decode to at least 32 bytes. The example placeholder is rejected on purpose. The error does not print a usable secret. Generate a new local key and keep it in `.env` only.

**Bootstrap administrator errors.** Set both username and password, or neither. The password must be 12 to 128 characters and must not match the username. If an administrator already exists, bootstrap will not replace it. Remove the bootstrap password from the environment after the first successful start.

**Flyway migration failures.** Do not edit V1, V2, or V3 after they have been applied. A checksum mismatch means a file that already ran was changed. Fix the database by restoring a clean volume in local development, not by editing applied migrations. This step expects the schema history to stop at version 3.

**Authentication failures.** 401 with `Authentication is required` means the access token is missing, expired, or no longer matches `token_version`. Sign in again after a password change. 401 with `Invalid username or password` is also used for a locked account. 403 after login usually means `must_change_password` is still true.

**Refresh returns 401 immediately.** Send the CSRF cookie and `X-XSRF-TOKEN`, and send the `refresh_token` cookie. A second overlapping refresh revokes the family.

**Testcontainers will not start.** Docker must be running before Maven. A first failure can be cached for that JVM. Start Docker and run `mvn verify` again. Tests do not read `.env`.

**Health is up but a write returns 500.** Check the log for `request failed referenceId=...`. The response message is `An unexpected error occurred` and does not include SQL or the request body.

## J. Current feature status

### Completed

- Backend skeleton, configuration profiles, Flyway schema, and health check
- Authentication, refresh-token rotation, logout, password change, roles, and method security
- Master data for categories and their attribute labels, vendors, branch offices, and units
- Stock lot create, edit, get, and search
- Initial `RECEIPT` and quantity-correction `ADJUSTMENT` movements
- Audit events that store field names only

### Not implemented

- Transfer requests and transfer lines
- Returns and the return conditions `GOOD`, `NEEDS_REPAIR`, `UNREPAIRABLE`, and `EXEMPTION`
- Movement types other than `RECEIPT` and `ADJUSTMENT` through the API
- Dashboards, reports, and a browser application
- Demo or seed business data
- Branch-office stock balances
- A stock-lot activate or deactivate API
- Exposure of `reorder_level` or `low_stock_threshold`

### Limitations

- The last dependency scan used a cached NVD database. It is not a claim that a fresh vulnerability database was downloaded. See the backend README. No vulnerability suppressions were added.
- Login rate limits and account lockout live in one process. More than one API instance needs a shared limiter later.
- Account lockout can be triggered by someone who knows a username. The error message stays generic.
- `reorder_level` remains null.
- After a transfer exists, purchase history and attribute values cannot be corrected through this API. Only the name, rack, parts number, and serial number can change.
- A lot with on-hand quantity 0 stays searchable. A future transfer step must refuse it, and must also refuse inactive masters.

### Planned next

Step 5 is transfers from the central warehouse to a branch office. Step 6 is returns. Neither is available yet.
