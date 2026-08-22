# DEV-006 developer test plan

## Traceability

| Production file or boundary | Focused evidence |
|---|---|
| `ApiController.java` application-summary OpenAPI schema | `ApplicationOpenApiTest`, `schema.contract.test.ts` |
| `scripts/export-openapi.ps1`, generated `schema.d.ts` | `npm run api:check`, `schema.contract.test.ts` |
| `http/csrf.ts`, `http/apiClient.ts` | `csrf.test.ts`, `apiClient.test.ts`, `securityRegression.test.ts`, backend `CsrfApiTest` |
| `backendMappers.ts`, `backendServices.ts`, `services.ts` | `backendMappers.test.ts`, `backendServices.test.ts` |
| `normalizeServiceError.ts` | `normalizeServiceError.test.ts`, authentication/dashboard component tests |
| `useSessionController.ts`, `App.tsx` | `useSessionController.test.tsx`, `App.test.tsx` |
| `LoginPage.tsx`, `VerifyOtpPage.tsx` | `AuthenticationPages.test.tsx`, deterministic and live Playwright journeys |
| `DashboardPage.tsx` | `DashboardPage.test.tsx`, deterministic and live Playwright journeys |
| `vite.config.ts`, Playwright configs and fixtures | 8 deterministic cases and 1 live integration case |
| Cookie attributes, logout clearing, CSRF enforcement | backend `WebAuthenticationApiTest`, `CsrfApiTest`, live Playwright cookie assertions |

## Required verification

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
npm --prefix frontend run verify:integration
docker compose config --quiet
git diff --check
```

## Observed result

On 2026-08-22, PostgreSQL 17 verification completed with **148 backend tests**, **62 frontend
tests across 18 files**, **8 deterministic Playwright cases**, and **1 live Playwright
integration journey**; all reported zero failures. API drift, TypeScript, lint, production build,
Compose validation, and diff checks also exited successfully.
