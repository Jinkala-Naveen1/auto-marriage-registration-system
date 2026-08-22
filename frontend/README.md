# Auto Marriage Registration — Citizen Frontend Foundation

Responsive React/TypeScript frontend for the `frontend-01` citizen vertical slice. It delivers landing, mobile login, OTP verification, protected citizen dashboard, logout, and an explicit application-wizard coming-soon boundary in English and Telugu.

## Run locally

```powershell
npm install
npm run dev
```

The application uses backend services generated from the authoritative OpenAPI contract. Vite
proxies API calls to `http://127.0.0.1:8080` unless `VITE_BACKEND_PROXY_TARGET` overrides it.
Deterministic service and HTTP fixtures remain test-only.

Development-only sign-in:

- Mobile: any valid Indian mobile number, such as `9876543210`
- OTP: `123456`

This OTP is not production authentication.

## Routes

| Route | Purpose |
|---|---|
| `/` | Public landing |
| `/login` | Citizen mobile login |
| `/verify-otp` | OTP verification with safe in-memory challenge state |
| `/citizen/dashboard` | Protected citizen dashboard |
| `/citizen/applications/new` | Explicit coming-soon boundary for the deferred wizard |

## Quality commands

```powershell
npm run typecheck
npm run lint
npm run test:run
npm run test:a11y
npm run build
npm run e2e
npm run e2e:integration
npm run verify:integration
npm run verify
```

`npm run e2e` runs desktop and 320px Chrome journeys plus reviewed English/Telugu screenshot comparisons. Visual baselines live beside `e2e/visual-regression.spec.ts`.
`npm run e2e:integration` requires a healthy Compose backend and exercises real OTP login,
cookie session restoration, PostgreSQL-backed dashboard data, logout, and route protection.
`npm run verify:integration` also checks generated API drift, all unit tests, and the production build.

To refresh the contract from the running backend:

```powershell
powershell -File ..\scripts\export-openapi.ps1
npm run api:generate
```

## Architecture and security boundaries

- Material UI provides primitives; theme tokens live in `src/app/theme.ts`.
- TanStack Query owns dashboard server state; forms use React Hook Form and Zod.
- User-visible copy comes from equal-key English/Telugu resources in `src/i18n/resources.ts`.
- Authentication credentials are not stored in JavaScript, URLs, localStorage, console, or telemetry. Only the non-sensitive locale preference is persisted.
- Browser authentication uses the backend's HttpOnly `AMRS_SESSION` cookie. The readable
  `AMRS_CSRF` value is echoed as `X-CSRF-Token` for authenticated unsafe requests.
- Session restoration runs before protected routes decide whether to render or redirect, and
  logout clears cached authenticated data.
- Feature pages consume stable service models and do not import transport DTOs directly.

## Current boundary

The integrated slice ends at the dashboard. Creating or editing an application in the citizen
wizard is still unavailable. The development OTP is never a production authentication provider.

