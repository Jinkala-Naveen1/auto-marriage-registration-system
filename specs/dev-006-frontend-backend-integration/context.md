# DEV-006 context — Frontend-backend integration

## Delivered

- Reproducible OpenAPI export and generated TypeScript schema with a drift check.
- Credentialed OpenAPI client with narrow public-OTP CSRF exemptions and sanitized errors.
- Backend service adapters for authentication and privacy-safe application summaries.
- Session-aware routing that waits for restoration and clears query data on auth loss.
- Localized authentication, dashboard, logout, validation, rate, network, timeout, and server
  recovery behavior.
- Deterministic mock-backed browser coverage plus a separate live Compose integration gate.

## Local workflow

```powershell
docker compose up --build -d
powershell -File scripts/export-openapi.ps1
npm --prefix frontend run api:generate
npm --prefix frontend run verify:integration
docker compose down
```

Normal teardown preserves the PostgreSQL named volume. The live gate assumes the backend is
healthy and never starts services or deletes data implicitly. OTP `123456`, insecure cookies,
and fixed development peppers are restricted to the explicit local/test environment.

## Retained boundaries

The citizen wizard remains a coming-soon route. GAP-003 through GAP-017 retain their recorded
statuses; in particular, no production OTP provider, legal issuance, or government integration
is claimed.
