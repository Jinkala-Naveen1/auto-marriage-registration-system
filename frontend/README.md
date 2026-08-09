# Auto Marriage Registration — Citizen Frontend Foundation

Responsive React/TypeScript frontend for the `frontend-01` citizen vertical slice. It delivers landing, mobile login, OTP verification, protected citizen dashboard, logout, and an explicit application-wizard coming-soon boundary in English and Telugu.

## Run locally

```powershell
npm install
npm run dev
```

The frontend is intentionally backend-independent. It uses typed deterministic mock services from `src/api/mockServices.ts`; these are view fixtures, not a provisional backend contract.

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
npm run verify
```

`npm run e2e` runs desktop and 320px Chrome journeys plus reviewed English/Telugu screenshot comparisons. Visual baselines live beside `e2e/visual-regression.spec.ts`.

## Architecture and security boundaries

- Material UI provides primitives; theme tokens live in `src/app/theme.ts`.
- TanStack Query owns dashboard server-state simulation; forms use React Hook Form and Zod.
- User-visible copy comes from equal-key English/Telugu resources in `src/i18n/resources.ts`.
- Authentication credentials are not stored in JavaScript, URLs, localStorage, console, or telemetry. Only the non-sensitive locale preference is persisted.
- The mock session is process/page-memory state. Refreshing a protected route requires sign-in again.
- The future integration adapter must use the authoritative generated OpenAPI client and approved HttpOnly-cookie/CSRF contract. Feature pages must not import transport DTOs directly.

## Deferred integration

Backend endpoint paths, schemas, error codes, HttpOnly-cookie attributes, CSRF behavior, and real frontend/backend integration are deliberately excluded. They are tracked in `docs/implementation/gaps.md` and must be resolved by a later convergence ticket after both development streams stabilize.

