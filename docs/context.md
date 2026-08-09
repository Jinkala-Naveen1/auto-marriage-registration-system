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
- Draft certificate number and public verification code.
- OpenAPI JSON at `/v3/api-docs`, verified against the typed draft and error schemas.
- PostgreSQL-backed integration tests and a PowerShell smoke test.

## Functional areas — status

| Functional area | Description | Status |
|---|---|---|
| Prototype registration flow | Citizen application and registrar review demonstration | Prototype implemented with durable PostgreSQL domain state |
| Backend platform foundation | Flyway-managed persistence and optimistic application updates | Implemented (`dev-002`); verified against the reviewed requirements baseline |
| Citizen application drafts | Typed, durable, resumable application drafts | Implemented (`dev-003`); 41 backend tests pass against PostgreSQL 17 |
| Backend requirements baseline | Production-oriented requirements documentation | In Review (`dev-001`); pending Product / Government programme owner approval |

## Active specs

None. `dev-003-citizen-application-drafts` completed on 2026-08-09.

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
| `backend/src/main/java/com/automarriage/Application.java` | Spring Boot entry point |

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
| QA | Not selected for `dev-002`. |

## SDLC entry points

| Goal | Command |
|---|---|
| New capability | `/workflows.new` |
| Enhance existing capability | `/workflows.enhance` |
| Bug fix | `/workflows.fix` |
| Guide | `ai-sdlc/GETTING-STARTED.md` |
