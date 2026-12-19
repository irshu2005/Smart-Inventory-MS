# Smart Inventory Management System

Web migration of the original Swing desktop inventory ledger into a **Spring Boot REST API** and **React** operator console. It reuses the existing MySQL `mydb` schema and keeps the same warehouse rules: SHA-256 credentials, soft-delete via `dflag`, and **Good-only restock** on returns.

## Purpose

Give a single warehouse operator a production-style web desk to:

- register categories, vendors, branch offices, and unit types
- enter purchase stock
- query inventory
- transfer stock to branch offices
- receive returns with damage status
- manage the signed-in operator account securely

The original desktop app under `Smart-Inventory-MS/` is left untouched. New work lives in sibling folders:

| Folder | Role |
|--------|------|
| `Smart-Inventory-MS/` | Original Java Swing + Hibernate desktop app |
| `smart-inventory-api/` | Spring Boot 3.4 REST API (Java 21, JPA, JWT) |
| `smart-inventory-web/` | React 19 + Vite operator UI |

## Features

### Authentication & account
- JWT login against `LoginUser` (SHA-256 password hash, same as Swing)
- Profile menu (top right): account details, change password, session info, about, sign out
- Change password: locked current username, current-password check, new/confirm match
- Wrong password on change does **not** force logout

### Initial records
- Categories (returnable / non-returnable) with ordered specification labels
- Vendors
- Branch offices
- Unit types

### Operations
- Item entry (purchase order, category, vendor, unit, qty, rate, specs)
- Stock query with filters
- Transfer to branch offices (reduces on-hand quantity)
- Returns of open transfer lines with status: Good / Unrepairable / Needs Repair / Exemption
- **Only “Good” returns restock** inventory

### Console UX
- Sidebar navigation for operations and masters
- Sticky top bar with live ledger clock and operator profile
- Dashboard counts for items, categories, vendors, open transfers

## Tech stack

- **Backend:** Java 21, Spring Boot 3.4, Spring Security (stateless JWT), Spring Data JPA, MySQL 8
- **Frontend:** React 19, React Router 7, Vite 8
- **DB:** existing MySQL database `mydb` (Hibernate naming preserved)

## Prerequisites

- JDK 21+
- Maven 3.9+
- Node.js 20.19+ (Vite 8)
- MySQL 8 with database `mydb` (or allow create via JDBC URL)
- Update DB credentials in `smart-inventory-api/src/main/resources/application.properties` if needed

## Default login

| Field | Value |
|-------|-------|
| Username | `ADMIN` |
| Password | `ADMIN` |

If no active login user exists, the API seeds `ADMIN` / `ADMIN` on startup.

## How to run

### 1. API

```bash
cd smart-inventory-api
mvn -DskipTests spring-boot:run
```

API: `http://localhost:8080`

### 2. Web UI

```bash
cd smart-inventory-web
npm install
npm run dev
```

UI: `http://localhost:5173` (proxies `/api` → `8080`)

Prefer `http://localhost:5173` over `127.0.0.1` (CORS allows both).

### Suggested first-use flow

1. Sign in as `ADMIN` / `ADMIN`
2. Create Categories, Vendors, Branch offices, Unit types
3. Enter items under **Item entry**
4. Confirm stock under **Stock query**
5. Transfer to a branch office, then return with **Good** to restock

## Project layout (API)

```
smart-inventory-api/
  src/main/java/com/smartinventory/
    config/       Security, CORS, data seed
    controller/   REST endpoints under /api/**
    dto/          Requests & responses
    entity/       JPA entities mapped to existing tables
    repository/   Spring Data repositories
    security/     JWT + SHA-256 encoder
    service/      Business rules
```

## Main API routes

| Method | Path | Notes |
|--------|------|-------|
| POST | `/api/auth/login` | Public |
| POST | `/api/auth/change-password` | Authenticated |
| GET | `/api/auth/me` | Profile |
| GET | `/api/dashboard` | Counts |
| CRUD | `/api/categories`, `/api/vendors`, `/api/branch-offices`, `/api/units` | Masters |
| CRUD | `/api/items` | Stock items |
| GET | `/api/stock` | Search |
| GET | `/api/transfers/open` | Returnable open transfers |
| POST | `/api/transfers` | Outbound transfer |
| POST | `/api/returns` | Inbound return |

## End-to-end verification (latest run)

Covered and passing:

- Login success / failure
- Dashboard + profile
- Change-password validation (wrong current, mismatch)
- Category / vendor / office / unit create + update
- Item create, stock search
- Transfer reduces qty; over-qty rejected
- Return unrepairable does not restock; Good restocks
- All main UI pages load; profile modal; stock search in browser

## Future work

Planned improvements to take this further toward a full production warehouse platform:

- **Roles & multi-user access** — separate admin / clerk / auditor roles with fine-grained permissions
- **Low-stock & reorder alerts** — thresholds per item/category with dashboard notifications
- **Audit trail** — immutable history of transfers, returns, and credential changes
- **Reports & export** — PDF/Excel for stock on hand, transfer slips, return dock summaries
- **Barcode / QR scanning** — faster item entry and transfer picking
- **Attachments** — purchase invoices and return photos
- **Email / WhatsApp notifications** — transfer and return confirmations
- **Hardened deployment** — env-based secrets, HTTPS, production CORS, Docker Compose (API + MySQL + UI)
- **Automated test suite** — CI unit + API + Playwright jobs on every PR
- **Offline / PWA mode** — limited stock lookup when the warehouse network drops
- **Optional retirement of Swing** — once web parity is complete, archive the desktop client

## Notes

- Soft delete uses existing `dflag` columns (`statusFlag` in JPA).
- Physical table/column names match the Swing Hibernate model (`PhysicalNamingStrategyStandardImpl`).
- JWT secret in `application.properties` is for local development only — change it before any shared deployment.

## License / credit

Original desktop project is available for learning and extension. If you reuse that code, keep attribution to the original author as noted in `Smart-Inventory-MS/README.md`.
