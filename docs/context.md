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

- Development OTP authentication and citizen/registrar roles.
- PostgreSQL-backed prototype users, marriage applications, lifecycle history, and draft certificates; Flyway manages the local schema.
- Citizen draft, submission, correction, and status tracking, plus registrar correction, rejection, and explicit approval paths.
- Typed version-1 citizen drafts with partial save/resume, deterministic validation errors, privacy-safe summaries, and lossless prototype JSON compatibility.
- Optimistic application updates: `PUT /api/applications/{id}` requires a quoted numeric `If-Match`; stale versions are rejected with HTTP 409.
- Transactional submission readiness and lifecycle enforcement with durable, restart-safe
  idempotency; submission requires quoted `If-Match` and `Idempotency-Key` headers.
- Draft certificate number and public verification code.
- OpenAPI JSON at `/v3/api-docs`, verified against the typed draft and error schemas.
- PostgreSQL-backed integration tests and a PowerShell smoke test.
- Frontend citizen foundation under `frontend/`: responsive English/Telugu landing, mock mobile login/OTP, protected dashboard, logout, and application-wizard coming-soon boundary.
- Frontend uses typed deterministic mocks only; backend/OpenAPI/HttpOnly-cookie integration is deferred to GAP-018.

## Functional areas — status

| Functional area | Description | Status |
|---|---|---|
| Prototype registration flow | Citizen application and registrar review demonstration | Prototype implemented with durable PostgreSQL domain state |
| Backend platform foundation | Flyway-managed persistence and optimistic application updates | Implemented (`dev-002`); verified against the reviewed requirements baseline |
| Citizen application drafts | Typed, durable, resumable application drafts | Implemented (`dev-003`); 41 backend tests pass against PostgreSQL 17 |
| Submission readiness and lifecycle | Typed readiness, actor transition policy, source-state CAS, and durable idempotent submission | Implemented (`dev-004`); verified against PostgreSQL 17 |
| Backend requirements baseline | Production-oriented requirements documentation | In Review (`dev-001`); pending Product / Government programme owner approval |
| Frontend citizen foundation | React/Vite citizen landing, mock authentication, protected dashboard, localization, accessibility, and browser-test foundation | Implemented (`frontend-01`); frontend-only, integration deferred to GAP-018 |

## Active specs

None. `dev-003-citizen-application-drafts`, `dev-004-submission-lifecycle`, and
`frontend-01-frontend` are complete.

## Package map

| Path | Responsibility |
|---|---|
| `backend/src/main/java/com/automarriage/ApiController.java` | Prototype HTTP API, including optimistic application PUT handling |
| `backend/src/main/java/com/automarriage/Store.java` | Application service and process-local bearer-token handling |
| `backend/src/main/java/com/automarriage/draft/` | Typed draft contract, validation, versioned JSONB codec, and compatibility failures |
| `backend/src/main/java/com/automarriage/api/` | Typed application responses, summaries, history, and stable API errors |
| `backend/src/main/java/com/automarriage/persistence/` | Persistence ports, typed records, and Spring JDBC PostgreSQL adapters |
| `backend/src/main/resources/db/migration/` | Flyway-managed PostgreSQL schema migrations |
| `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java` | Stable draft and request error handling |
| `backend/src/main/java/com/automarriage/submission/` | Submission readiness, transactional orchestration, and replay-safe errors |
| `backend/src/main/java/com/automarriage/lifecycle/` | Closed actor-aware lifecycle transition policy |
| `backend/src/main/java/com/automarriage/Application.java` | Spring Boot entry point |
| `frontend/src/app/` | React bootstrap, providers, theme, routing, and protected-route composition |
| `frontend/src/features/` | Public, authentication, and citizen dashboard feature UI/logic |
| `frontend/src/api/` | Generated-client-compatible service ports, safe errors, and deterministic mock adapter |
| `frontend/src/i18n/` | Complete English/Telugu resources and locale switching |
| `frontend/e2e/` | Desktop/mobile functional and visual Playwright coverage |

## Behavior pins

- The system does not issue a legally valid marriage certificate without explicit authorized registrar action and approved production infrastructure.
- Development OTP `123456` is prototype-only and must not be treated as a production authentication mechanism.
- Bearer tokens remain process-local; persisted identity does not make sessions durable.
- Application PUT requires a quoted numeric `If-Match`; a missing header returns 428, a malformed header returns 400, and a stale version returns 409.
- Production requirements must preserve human authority over approval and rejection.

## Intentional non-goals for the current prototype

- Production identity/access, persistent or refreshable sessions, and production OTP.
- Object storage, OCR, configurable validation, office-scoped authorization, and production audit hardening.
- Digital signatures, legal certificate issuance, payments, biometrics, AI legal decisions, and government integrations.

## Test tracks

| Track | State |
|---|---|
| Dev | Completed for `dev-002`; `specs/dev-002-platform-foundation-persistence/test-plan-dev.md` maps implemented production types to PostgreSQL-backed tests. Supplied verification evidence reports 27 tests with zero failures and zero errors. |
| Dev (`dev-003`) | Completed; `specs/dev-003-citizen-application-drafts/test-plan-dev.md` maps typed drafts, codec, persistence, API, concurrency, restart, and OpenAPI evidence. Central verification reports 41 tests with zero failures and zero errors. |
| Dev (`dev-004`) | Completed; `specs/dev-004-submission-lifecycle/test-plan-dev.md` maps readiness, lifecycle, idempotency, concurrency, HTTP, restart, and OpenAPI evidence. |
| QA | Not selected for `dev-002`. |
| Frontend Dev | Completed for `frontend-01`; 9 Vitest files/15 tests plus 8 Playwright functional/visual cases passed. |
| Frontend QA | All 15 active frontend ACs map to 25 QA cases; automated browser/accessibility evidence exists, while manual screen-reader and government Telugu-copy approval remain external activities. |

## SDLC entry points

| Goal | Command |
|---|---|
| New capability | `/workflows.new` |
| Enhance existing capability | `/workflows.enhance` |
| Bug fix | `/workflows.fix` |
| Guide | `ai-sdlc/GETTING-STARTED.md` |
