# DEV-006 Frontend–Backend Integration Design

**Date:** 2026-08-22  
**Status:** Approved in chat; awaiting written-spec review  
**Delivery:** DEV-006  

## Objective

Connect the existing React citizen foundation to the authoritative Spring Boot API and prove the complete browser journey against PostgreSQL. DEV-006 replaces runtime mocks for login, OTP verification, session restoration, logout, and the citizen dashboard while preserving the existing frontend service boundaries.

## Scope

DEV-006 includes:

- browser OTP challenge creation and verification through the canonical `/api/auth/otp-challenges` endpoints;
- HttpOnly cookie session use with `credentials: include`;
- CSRF propagation from the readable `AMRS_CSRF` cookie to `X-CSRF-Token` on unsafe authenticated requests;
- session restoration through `GET /api/auth/session`;
- durable logout through `POST /api/auth/logout`;
- citizen dashboard data through `GET /api/applications/mine`;
- generated TypeScript contract artifacts sourced from `/v3/api-docs`;
- safe frontend error normalization for backend status codes and error bodies;
- local same-origin development through the Vite proxy;
- unit, integration, backend-contract, and live Playwright verification.

DEV-006 does not implement the marriage-application wizard, document UI, registrar UI, mobile integration, OCR, object storage, or legal certificate issuance. The existing application “coming soon” boundary remains unchanged.

## Architecture

The backend OpenAPI document is the contract authority. A repeatable generation command produces TypeScript client artifacts in a clearly generated directory. Generated files are not imported directly by React features. A handwritten adapter implements the existing `AuthenticationService` and `CitizenDashboardService` ports and translates generated transport models into the stable frontend models.

Runtime service selection is explicit. Normal application builds use the real HTTP adapter. Tests may inject deterministic mock services at the application boundary; production code does not silently fall back to mocks after network or contract failures.

The HTTP layer owns base URL resolution, cookie credentials, JSON parsing, timeouts, abort signals, CSRF headers, and transport error construction. Feature components continue to own presentation and recovery behavior, not protocol details.

## Authentication and Session Flow

1. Login submits the mobile number to `POST /api/auth/otp-challenges` with channel `WEB`.
2. The returned challenge reference is held only in route state or short-lived in-memory state. It is not written to local storage, logs, or analytics.
3. OTP verification calls `POST /api/auth/otp-challenges/{challengeRef}/verify`.
4. The browser accepts `AMRS_SESSION` and `AMRS_CSRF` cookies from the response. JavaScript never reads the HttpOnly session cookie.
5. On application startup and protected-route refresh, `GET /api/auth/session` establishes the authentication state before routing decides whether to redirect.
6. Logout reads the CSRF cookie, sends it in `X-CSRF-Token`, and calls `POST /api/auth/logout`. Whether logout succeeds or the session is already absent, the frontend clears cached citizen data and returns to the public route. Network failures remain visible and do not falsely claim server-side revocation.

Authentication state has three explicit phases: checking, authenticated citizen, and unauthenticated. Protected content is never rendered while session restoration is pending.

## CSRF and Cookie Policy

Every request uses `credentials: include`. Safe methods do not send a CSRF header. Unsafe authenticated methods read the exact `AMRS_CSRF` cookie value, decode it safely, and send it as `X-CSRF-Token`. Public OTP creation and verification remain exempt according to the backend contract.

The frontend does not persist credentials, OTPs, or CSRF values in Web Storage. The Vite development server proxies `/api` and `/v3/api-docs` to Spring Boot so local browser requests remain same-origin. Production deployment must expose the frontend and API through a compatible same-site origin arrangement; cross-origin credential configuration is not introduced by DEV-006.

## Contract Generation

The repository provides commands to:

- obtain the backend OpenAPI JSON from a running backend or a deterministic test export;
- generate the TypeScript client artifacts;
- verify generation is reproducible and the committed/runtime adapter compiles against it;
- fail CI when the authoritative contract and generated artifacts drift.

Generator output is treated as replaceable code. Custom error handling, mappings, and application behavior live outside the generated directory. Backend endpoints or DTOs are not duplicated manually to bypass a generation mismatch.

## Data Mapping

The adapter maps the backend session response into the existing citizen session model. It maps application summaries into `CitizenApplicationSummary`, including application ID, number, party display names, status, updated time, and next action. Unknown future enum values degrade to a safe generic display state rather than crashing or exposing raw backend content.

The dashboard continues to display privacy-safe summaries only. Full drafts, identity metadata, evidence references, and address details are not requested by this slice.

## Error Handling

The HTTP layer captures HTTP status, backend stable error code, correlation reference when supplied, validation errors, and a safe fallback message. The normalization layer maps these into the existing frontend categories:

- `401` to unauthenticated and session reset;
- `403` to forbidden, with `CSRF_VALIDATION_FAILED` remaining distinguishable for recovery and diagnostics;
- `400` and `422` validation bodies to validation;
- `429` to rate-limited;
- abort/timeout and network failures to their existing categories;
- unexpected `5xx` responses to server errors without exposing response internals.

No credentials, OTP values, cookie contents, authorization headers, or sensitive response bodies may appear in console output or user-visible diagnostics.

## Testing Strategy

Development follows test-driven implementation. Coverage includes:

- unit tests for cookie parsing, CSRF selection, response mapping, and error normalization;
- adapter tests with controlled HTTP responses for OTP, session, logout, and dashboard behavior;
- component tests using injected services for loading, unauthenticated, expired-session, error, and success states;
- an OpenAPI generation/drift gate;
- backend tests for browser cookie attributes and CSRF behavior where existing evidence is insufficient;
- Playwright against the live Vite frontend, Spring Boot backend, and PostgreSQL.

The final end-to-end journey starts from an unauthenticated browser, requests the explicit local-development OTP, verifies it, reaches the protected dashboard, confirms backend-sourced application state, logs out, and proves protected navigation redirects to login. A separate case restores an authenticated session after a page reload. Test setup may seed data through controlled backend fixtures or API operations, but Playwright does not intercept or mock application API calls in the live integration project.

## Configuration and Operations

Frontend configuration defines the development proxy target and optional deployed API base path without embedding secrets. The documented local workflow starts PostgreSQL and Spring Boot, starts Vite, generates or verifies the client contract, and runs the live Playwright project.

Local development may use OTP `123456` only under the backend's explicit `local` profile. DEV-006 does not weaken backend production startup protections or cookie security defaults.

## Acceptance Criteria

DEV-006 is complete when:

1. Runtime frontend authentication and dashboard behavior use the Spring Boot API rather than deterministic mocks.
2. The TypeScript API contract is generated from the backend OpenAPI document and guarded against drift.
3. Browser credentials remain in HttpOnly cookies and unsafe authenticated requests satisfy the backend CSRF contract.
4. Refresh restores a valid session; expired or revoked sessions reliably return the user to login.
5. Logout revokes the backend session, clears client caches, and protects citizen routes.
6. Backend errors map into safe, recoverable frontend states without leaking sensitive data.
7. Existing English/Telugu, accessibility, responsive, unit, and visual-regression behavior remains passing.
8. A non-mocked Playwright journey passes against Vite, Spring Boot, and PostgreSQL.
9. README, project context, test traceability, and GAP-018 are synchronized with executable evidence.

## Delivery Boundaries

DEV-006 may make narrowly required backend changes for OpenAPI completeness, local same-origin integration, or proven contract defects. It must not expand backend product behavior or add frontend workflows beyond the existing citizen foundation. Any discovered application-wizard requirement is recorded as a follow-on delivery rather than absorbed into this integration slice.
