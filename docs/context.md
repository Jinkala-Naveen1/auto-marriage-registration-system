# Project context — Auto Marriage Registration System

> **Agents:** Read this file first on every command invocation. Updated through the AI-SDLC workflow.

## Project

| Property | Value |
|---|---|
| Service | Auto Marriage Registration System |
| Runtime | Java 21 / Spring Boot backend; Flutter client |
| Backend location | `backend/` |
| Package root | `com.automarriage` |
| Database target | PostgreSQL |
| Build | Maven wrapper under `backend/` |
| Current maturity | End-to-end prototype; not production-ready |

## Current implemented state

- PostgreSQL-backed OTP challenges and revocable dual-mode sessions: web clients use HttpOnly
  SameSite=Lax session plus CSRF cookies and mobile clients use opaque bearer credentials.
- PostgreSQL-backed prototype users, marriage applications, lifecycle history, draft certificates,
  OTP challenges, and session hashes; Flyway manages the local schema.
- Citizen draft, submission, correction, and status tracking, plus registrar correction, rejection, and explicit approval paths.
- Typed version-1 citizen drafts with partial save/resume, deterministic validation errors, privacy-safe summaries, and lossless prototype JSON compatibility.
- Optimistic application updates: `PUT /api/applications/{id}` requires a quoted numeric `If-Match`; stale versions are rejected with HTTP 409.
- Transactional submission readiness and lifecycle enforcement with durable, restart-safe
  idempotency; submission requires quoted `If-Match` and `Idempotency-Key` headers.
- Draft certificate number and public verification code.
- Durable metadata-only evidence and declarations with optimistic citizen replacement, registrar review, correction invalidation/reconfirmation, and approval gates.
- OpenAPI JSON at `/v3/api-docs`, verified against the typed draft and error schemas.
- PostgreSQL-backed integration tests and a PowerShell smoke test.
- Integrated frontend citizen foundation under `frontend/`: responsive English/Telugu landing,
  backend OTP login, durable cookie session restoration, protected PostgreSQL-backed dashboard,
  logout, localized recoverable errors, and application-wizard coming-soon boundary.
- Generated OpenAPI types, stable frontend service models, credentialed requests, CSRF handling,
  and live Playwright coverage resolve GAP-018.

## Functional areas — status

| Functional area | Description | Status |
|---|---|---|
| Prototype registration flow | Citizen application and registrar review demonstration | Prototype implemented with durable PostgreSQL domain state |
| Backend platform foundation | Flyway-managed persistence and optimistic application updates | Implemented (`dev-002`); verified against the reviewed requirements baseline |
| Citizen application drafts | Typed, durable, resumable application drafts | Implemented (`dev-003`); 41 backend tests pass against PostgreSQL 17 |
| Submission readiness and lifecycle | Typed readiness, actor transition policy, source-state CAS, and durable idempotent submission | Implemented (`dev-004`); verified against PostgreSQL 17 |
| Secure authentication and sessions | Durable OTP challenges, browser cookie/CSRF sessions, mobile bearer sessions, revocation, expiry, and compatibility adapters | Implemented (`dev-005`); 141 backend tests pass against PostgreSQL 17 |
| Document evidence workflow | Six-item metadata checklist, two declarations, registrar review, correction/resubmission, and approval gate | Implemented (`dev-007`); PostgreSQL-backed workflow, race, restart, OpenAPI, and privacy tests |
| Backend requirements baseline | Production-oriented requirements documentation | In Review (`dev-001`); pending Product / Government programme owner approval |
| Frontend citizen foundation | React/Vite citizen landing, authentication, protected dashboard, localization, accessibility, and browser-test foundation | Implemented (`frontend-01`) and connected to the backend by `dev-006` |
| Frontend-backend integration | Generated API contract, browser cookie/CSRF session, dashboard adapter, errors, and live E2E | Implemented (`dev-006`); GAP-018 resolved, citizen wizard remains deferred |

## Active specs

None. `dev-003-citizen-application-drafts`, `dev-004-submission-lifecycle`,
`dev-005-secure-auth-sessions`, `frontend-01-frontend`,
`dev-006-frontend-backend-integration`, and `dev-007-document-evidence-workflow` are complete.

## Package map

| Path | Responsibility |
|---|---|
| `backend/src/main/java/com/automarriage/ApiController.java` | Prototype HTTP API, including optimistic application PUT handling |
| `backend/src/main/java/com/automarriage/Store.java` | Application service consuming authenticated principals |
| `backend/src/main/java/com/automarriage/auth/` | OTP challenge policy, durable sessions, HTTP authentication, credential resolution, and CSRF enforcement |
| `backend/src/main/java/com/automarriage/draft/` | Typed draft contract, validation, versioned JSONB codec, and compatibility failures |
| `backend/src/main/java/com/automarriage/api/` | Typed application responses, summaries, history, and stable API errors |
| `backend/src/main/java/com/automarriage/persistence/` | Persistence ports, typed records, and Spring JDBC PostgreSQL adapters |
| `backend/src/main/resources/db/migration/` | Flyway-managed PostgreSQL schema migrations |
| `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java` | Stable draft and request error handling |
| `backend/src/main/java/com/automarriage/submission/` | Submission readiness, transactional orchestration, and replay-safe errors |
| `backend/src/main/java/com/automarriage/lifecycle/` | Closed actor-aware lifecycle transition policy |
| `backend/src/main/java/com/automarriage/evidence/` | Closed evidence/declaration policy, citizen metadata APIs, and registrar review |
| `backend/src/main/java/com/automarriage/Application.java` | Spring Boot entry point |
| `frontend/src/app/` | React bootstrap, providers, theme, routing, and protected-route composition |
| `frontend/src/features/` | Public, authentication, and citizen dashboard feature UI/logic |
| `frontend/src/api/` | Generated OpenAPI contract, credentialed HTTP/CSRF client, backend adapters, stable service models, safe errors, and test mocks |
| `frontend/src/i18n/` | Complete English/Telugu resources and locale switching |
| `frontend/e2e/` | Desktop/mobile functional and visual Playwright coverage |
| `frontend/e2e/live-integration.spec.ts` | Live Spring/PostgreSQL login, reload, dashboard, logout, cookie, and route-protection journey |

## Behavior pins

- The system does not issue a legally valid marriage certificate without explicit authorized registrar action and approved production infrastructure.
- Development OTP `123456` is restricted to explicit local/test configuration and must not be treated as a production authentication mechanism.
- Web sessions use HttpOnly SameSite=Lax cookies and matching CSRF cookie/header values for unsafe requests; mobile sessions use opaque bearer credentials.
- OTP challenges expire after 5 minutes, allow 5 attempts, and have a 30-second resend cooldown. Sessions slide their 30-minute idle expiry without exceeding the 12-hour absolute expiry.
- Production configuration requires secure cookies and cannot enable the development OTP provider.
- Deploying DEV-005 logs out the process-local-token prototype population once; durable DEV-005 sessions survive a backend context restart and can be revoked immediately.
- Application PUT requires a quoted numeric `If-Match`; a missing header returns 428, a malformed header returns 400, and a stale version returns 409.
- Production requirements must preserve human authority over approval and rejection.
- Evidence endpoints never accept binary content, paths, URLs, or caller-selected storage references; DEV-007 is metadata workflow simulation, not legal verification.

## Intentional non-goals for the current prototype

- An approved production identity provider, refresh-token/device management, and production OTP delivery.
- Object storage, OCR, configurable validation, office-scoped authorization, and production audit hardening.
- Digital signatures, legal certificate issuance, payments, biometrics, AI legal decisions, and government integrations.

## Test tracks

| Track | State |
|---|---|
| Dev | Completed for `dev-002`; `specs/dev-002-platform-foundation-persistence/test-plan-dev.md` maps implemented production types to PostgreSQL-backed tests. Supplied verification evidence reports 27 tests with zero failures and zero errors. |
| Dev (`dev-003`) | Completed; `specs/dev-003-citizen-application-drafts/test-plan-dev.md` maps typed drafts, codec, persistence, API, concurrency, restart, and OpenAPI evidence. Central verification reports 41 tests with zero failures and zero errors. |
| Dev (`dev-004`) | Completed; `specs/dev-004-submission-lifecycle/test-plan-dev.md` maps readiness, lifecycle, idempotency, concurrency, HTTP, restart, and OpenAPI evidence. |
| Dev (`dev-005`) | Completed; `specs/dev-005-secure-auth-sessions/test-plan-dev.md` maps every authentication production type to PostgreSQL-backed tests. Full verification reports 141 tests with zero failures and zero errors. |
| Dev (`dev-007`) | Completed; `specs/dev-007-document-evidence-workflow/test-plan-dev.md` maps evidence policy, persistence, APIs, lifecycle gates, concurrency, restart, privacy, and OpenAPI evidence. |
| QA | Not selected for `dev-002`. |
| Frontend Dev | Completed for `frontend-01`; 9 Vitest files/15 tests plus 8 Playwright functional/visual cases passed. |
| Dev (`dev-006`) | Completed; 148 backend tests, 18 frontend files/62 tests, 8 deterministic Playwright cases, and 1 live integration journey passed. |
| Frontend QA | All 15 active frontend ACs map to 25 QA cases; automated browser/accessibility evidence exists, while manual screen-reader and government Telugu-copy approval remain external activities. |

## SDLC entry points

| Goal | Command |
|---|---|
| New capability | `/workflows.new` |
| Enhance existing capability | `/workflows.enhance` |
| Bug fix | `/workflows.fix` |
| Guide | `ai-sdlc/GETTING-STARTED.md` |
