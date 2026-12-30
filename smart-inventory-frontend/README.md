# Smart Inventory Frontend

React + TypeScript + Vite single-page application for the Smart Inventory Management System.

## Run locally

```powershell
cd smart-inventory-frontend
Copy-Item .env.example .env
npm install
npm run dev
```

Opens at `http://localhost:5173` and proxies `/api` to `http://localhost:8080`.

## Verification commands

```powershell
npm run typecheck
npm run lint
npm run build
```

## Auth & Security Notes
- Access tokens are kept in memory only (never `localStorage` or `sessionStorage`).
- Refresh tokens are HttpOnly `SameSite=Strict` cookies; refresh and logout send `X-XSRF-TOKEN` read from the `XSRF-TOKEN` cookie.
- Concurrent 401 responses share a single in-flight refresh promise to avoid triggering refresh-token reuse detection.
