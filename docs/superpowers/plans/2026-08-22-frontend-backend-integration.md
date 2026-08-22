# DEV-006 Frontend–Backend Integration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the citizen frontend's runtime mocks with the authoritative Spring Boot API and prove login, session restoration, dashboard loading, logout, and route protection against PostgreSQL in a real browser.

**Architecture:** Generate TypeScript API paths from Spring Boot OpenAPI, use one shared credentialed HTTP client, and adapt generated transport types behind the existing frontend service ports. A session controller restores authentication before protected routing, while Playwright's live-integration project runs without API interception through Vite's same-origin proxy.

**Tech Stack:** Java 21, Spring Boot 3.5, springdoc OpenAPI, PostgreSQL 17, React 19, TypeScript 6, Vite 8, TanStack Query 5, Vitest 4, Playwright 1.62, `openapi-typescript`, and `openapi-fetch`.

**Spec:** `docs/superpowers/specs/2026-08-22-frontend-backend-integration-design.md`

## Global Constraints

- Keep the marriage-application wizard and all post-dashboard workflows out of DEV-006.
- Use only canonical `/api/auth/otp-challenges`, `/api/auth/session`, `/api/auth/logout`, and `/api/applications/mine` endpoints.
- JavaScript must never read the `AMRS_SESSION` HttpOnly cookie or persist credentials, OTPs, challenge references, or CSRF values in Web Storage.
- Send `credentials: "include"` on every API request and `X-CSRF-Token` only on unsafe authenticated requests.
- Keep runtime service selection explicit; network failures must never fall back to mocks.
- Preserve complete English/Telugu, WCAG 2.2 AA foundations, responsive behavior from 320px, and current visual snapshots.
- Use OTP `123456` only with the backend's explicit `local` or `test` profile.
- Preserve unrelated `.idea` working-tree changes.

## File Structure

- `frontend/src/api/generated/schema.d.ts`: replaceable OpenAPI-generated TypeScript paths and components.
- `frontend/src/api/http/apiClient.ts`: configured `openapi-fetch` client and safe transport-error conversion.
- `frontend/src/api/http/csrf.ts`: exact cookie parsing and CSRF middleware policy.
- `frontend/src/api/backendServices.ts`: adapter implementing existing frontend service ports.
- `frontend/src/api/backendMappers.ts`: pure session/application transport-to-view mappings.
- `frontend/src/app/session/useSessionController.ts`: session restoration and authenticated/anonymous transitions.
- `frontend/src/app/App.tsx`: dependency injection and three-phase route protection.
- `frontend/e2e/live-integration.spec.ts`: non-mocked browser journey.
- `frontend/playwright.integration.config.ts`: Vite plus live-backend Playwright project.
- `scripts/export-openapi.ps1`: deterministic contract acquisition and drift verification entrypoint.

---

### Task 1: Reproducible OpenAPI Contract Generation

**Files:**
- Modify: `frontend/package.json`
- Modify: `frontend/package-lock.json`
- Create: `frontend/src/api/generated/schema.d.ts`
- Create: `scripts/export-openapi.ps1`
- Create: `frontend/src/api/generated/schema.contract.test.ts`
- Modify if contract assertions fail: `backend/src/main/java/com/automarriage/auth/AuthenticationController.java`
- Modify if contract assertions fail: `backend/src/main/java/com/automarriage/ApiController.java`
- Test: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`

**Interfaces:**
- Produces: generated `paths` and `components` types from `http://127.0.0.1:8080/v3/api-docs`.
- Produces: scripts `api:generate` and `api:check` used by all later tasks and CI.

- [ ] **Step 1: Add failing backend OpenAPI assertions**

Extend `ApplicationOpenApiTest` to assert canonical path operations, `sessionCookie`, the `X-CSRF-Token` parameter on logout, `ChallengeRequest.clientType`, `SessionResponse`, `ApplicationSummary`, and structured `ApiError` schemas. Assert deprecated aliases are not consumed by DEV-006 tests.

- [ ] **Step 2: Run the focused backend contract test**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest' test`

Expected: FAIL only for missing/incomplete annotations, or PASS if DEV-005 already publishes every required contract detail.

- [ ] **Step 3: Make the authoritative OpenAPI complete**

Add only missing springdoc annotations and schema metadata. Do not alter endpoint behavior or create frontend-only DTOs.

- [ ] **Step 4: Add generation tooling and the generated schema**

Install exact dev/runtime dependencies through npm:

```powershell
npm --prefix frontend install openapi-fetch@0.15.0
npm --prefix frontend install --save-dev openapi-typescript@7.10.1
```

Add scripts:

```json
"api:generate": "openapi-typescript ../build/openapi.json -o src/api/generated/schema.d.ts",
"api:check": "npm run api:generate && git diff --exit-code -- src/api/generated/schema.d.ts"
```

`scripts/export-openapi.ps1` must accept `-Uri` and `-Output`, download JSON with `Invoke-RestMethod`, validate `openapi` and the five canonical paths, create only the output parent directory, and write UTF-8 JSON to `build/openapi.json`. It must fail non-zero when the backend is unavailable or required paths are absent.

- [ ] **Step 5: Generate and verify the contract**

Run:

```powershell
powershell -File scripts/export-openapi.ps1
npm --prefix frontend run api:generate
npm --prefix frontend run typecheck
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest' test
```

Expected: all commands exit `0`; generated paths include the canonical auth and dashboard operations.

- [ ] **Step 6: Commit**

```powershell
git add backend/src/main/java backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java frontend/package.json frontend/package-lock.json frontend/src/api/generated scripts/export-openapi.ps1
git commit -m "feat: generate frontend contract from backend OpenAPI"
```

### Task 2: Credentialed HTTP and CSRF Boundary

**Files:**
- Create: `frontend/src/api/http/csrf.ts`
- Create: `frontend/src/api/http/csrf.test.ts`
- Create: `frontend/src/api/http/apiClient.ts`
- Create: `frontend/src/api/http/apiClient.test.ts`
- Modify: `frontend/src/api/normalizeServiceError.ts`
- Modify: `frontend/src/api/normalizeServiceError.test.ts`

**Interfaces:**
- Produces: `readCookie(cookieHeader: string, name: string): string | undefined`.
- Produces: `csrfHeader(method: string, cookieHeader?: string): Record<string, string>`.
- Produces: `apiClient`, an `openapi-fetch` client parameterized by generated `paths`.
- Produces: `BackendServiceError` with `status`, `code`, `correlationId`, and safe validation metadata.

- [ ] **Step 1: Write failing CSRF and client tests**

Cover exact-name cookie selection, percent decoding, empty/malformed cookies, safe methods without CSRF, unsafe methods with `AMRS_CSRF`, `credentials: "include"`, AbortSignal forwarding, JSON and empty responses, safe correlation IDs, `401`, `403/CSRF_VALIDATION_FAILED`, `422`, `429`, network errors, and abort/timeouts. Assert raw cookie, OTP, and response-body values are absent from thrown error messages.

- [ ] **Step 2: Run RED**

Run: `npm --prefix frontend run test:run -- src/api/http/csrf.test.ts src/api/http/apiClient.test.ts src/api/normalizeServiceError.test.ts`

Expected: FAIL because the HTTP and CSRF modules do not exist and normalization lacks backend codes.

- [ ] **Step 3: Implement minimal transport behavior**

Configure `openapi-fetch` with base URL `import.meta.env.VITE_API_BASE_URL ?? ""` and `credentials: "include"`. Add middleware that reads `document.cookie` only for unsafe non-public calls and sets `X-CSRF-Token`. Convert non-success responses into a sanitized `BackendServiceError`; preserve `AbortError` identity.

- [ ] **Step 4: Run GREEN and quality gates**

Run:

```powershell
npm --prefix frontend run test:run -- src/api/http/csrf.test.ts src/api/http/apiClient.test.ts src/api/normalizeServiceError.test.ts
npm --prefix frontend run typecheck
npm --prefix frontend run lint
```

Expected: all commands pass with no console leakage assertions failing.

- [ ] **Step 5: Commit**

```powershell
git add frontend/src/api/http frontend/src/api/normalizeServiceError.ts frontend/src/api/normalizeServiceError.test.ts
git commit -m "feat: add credentialed frontend API transport"
```

### Task 3: Backend Authentication and Dashboard Adapters

**Files:**
- Create: `frontend/src/api/backendMappers.ts`
- Create: `frontend/src/api/backendMappers.test.ts`
- Create: `frontend/src/api/backendServices.ts`
- Create: `frontend/src/api/backendServices.test.ts`
- Modify: `frontend/src/api/services.ts`

**Interfaces:**
- Consumes: generated `paths`, `apiClient`, and `BackendServiceError` from Tasks 1–2.
- Produces: `createBackendServices(client = apiClient): Services`.
- Produces: stable frontend session and summary mappings, including safe fallback enum values.

- [ ] **Step 1: Write failing adapter tests**

Use a typed fake client to verify `WEB` challenge creation, path challenge reference verification, session role mapping, idempotent logout behavior, dashboard mapping from `id/brideName/groomName/updatedAt`, signal propagation, and transport-error preservation. Assert the adapter never calls deprecated `/api/auth/request-otp`, `/api/auth/verify-otp`, or `/api/me`.

- [ ] **Step 2: Run RED**

Run: `npm --prefix frontend run test:run -- src/api/backendMappers.test.ts src/api/backendServices.test.ts`

Expected: FAIL because the backend adapter and mappings do not exist.

- [ ] **Step 3: Implement the adapters**

Map backend roles other than `CITIZEN` to `{ kind: "forbidden-role" }`. Convert uppercase backend statuses and actions to existing kebab-case view values. Map unknown status to a new safe `unknown` display state and unknown action to `wait`; update `services.ts` unions and dashboard presentation accordingly without exposing raw values.

- [ ] **Step 4: Run GREEN**

Run:

```powershell
npm --prefix frontend run test:run -- src/api/backendMappers.test.ts src/api/backendServices.test.ts src/features/dashboard/dashboardMapper.test.ts
npm --prefix frontend run typecheck
npm --prefix frontend run lint
```

Expected: adapter, mapper, existing dashboard, typecheck, and lint pass.

- [ ] **Step 5: Commit**

```powershell
git add frontend/src/api frontend/src/features/dashboard
git commit -m "feat: adapt backend auth and dashboard APIs"
```

### Task 4: Session-Aware Application Routing

**Files:**
- Create: `frontend/src/app/session/useSessionController.ts`
- Create: `frontend/src/app/session/useSessionController.test.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/app/App.test.tsx`
- Modify: `frontend/src/app/providers/AppProviders.tsx`
- Modify: `frontend/src/test/setup.ts`

**Interfaces:**
- Consumes: `createBackendServices(): Services` from Task 3.
- Produces: `SessionController` with `phase: "checking" | "authenticated" | "anonymous"`, `authenticated()`, `unauthenticated()`, and `restore()`.
- Produces: `<App services?: Services>` so tests inject mocks while normal runtime selects backend services explicitly.

- [ ] **Step 1: Write failing session and route tests**

Cover initial session check, authenticated reload, anonymous redirect only after checking completes, forbidden-role redirect, `401` during dashboard load resetting the session, successful login transition, logout cache removal, logout network failure remaining visible, and no protected-content flash. Render `<App services={fakeServices}>` in tests.

- [ ] **Step 2: Run RED**

Run: `npm --prefix frontend run test:run -- src/app/session/useSessionController.test.tsx src/app/App.test.tsx`

Expected: FAIL because runtime defaults to mocks and authentication starts false without restoration.

- [ ] **Step 3: Implement session ownership and dependency injection**

Default `App` to `createBackendServices()` once, restore with `getSession`, keep `checking` until resolution, and use TanStack Query's client to remove citizen queries after logout or `401`. Keep mock construction only inside test setup/callers.

- [ ] **Step 4: Run GREEN and accessibility tests**

Run:

```powershell
npm --prefix frontend run test:run -- src/app/session/useSessionController.test.tsx src/app/App.test.tsx
npm --prefix frontend run test:a11y
npm --prefix frontend run typecheck
npm --prefix frontend run lint
```

Expected: session, route, accessibility, typecheck, and lint pass.

- [ ] **Step 5: Commit**

```powershell
git add frontend/src/app frontend/src/test
git commit -m "feat: restore browser sessions before routing"
```

### Task 5: Recoverable Authentication and Dashboard UI Errors

**Files:**
- Modify: `frontend/src/features/authentication/LoginPage.tsx`
- Modify: `frontend/src/features/authentication/VerifyOtpPage.tsx`
- Modify: `frontend/src/features/dashboard/DashboardPage.tsx`
- Create: `frontend/src/features/authentication/AuthenticationPages.test.tsx`
- Create: `frontend/src/features/dashboard/DashboardPage.test.tsx`
- Modify: `frontend/src/i18n/resources.ts`

**Interfaces:**
- Consumes: normalized `FrontendServiceError` and session callbacks.
- Produces: localized recovery states for invalid OTP, rate limiting, expiry, CSRF failure, network failure, and dashboard authentication loss.

- [ ] **Step 1: Write failing component tests**

Assert stable backend errors select safe English/Telugu messages, duplicate submission remains disabled, correlation references display only when sanitized, expired challenges return to login, dashboard `401` calls `onUnauthenticated`, logout failures show an error and do not redirect, and retry remains keyboard accessible.

- [ ] **Step 2: Run RED**

Run: `npm --prefix frontend run test:run -- src/features/authentication/AuthenticationPages.test.tsx src/features/dashboard/DashboardPage.test.tsx`

Expected: FAIL because pages currently collapse all failures to generic alerts and always redirect after logout.

- [ ] **Step 3: Implement minimal recoverable states**

Normalize caught errors at the feature boundary, add complete English/Telugu keys, reset session state only for unauthenticated responses, and await confirmed logout before navigation. Never render raw backend messages.

- [ ] **Step 4: Run GREEN and regression suite**

Run:

```powershell
npm --prefix frontend run test:run
npm --prefix frontend run test:a11y
npm --prefix frontend run typecheck
npm --prefix frontend run lint
```

Expected: every frontend unit/component/accessibility test passes.

- [ ] **Step 5: Commit**

```powershell
git add frontend/src/features frontend/src/i18n
git commit -m "feat: handle integrated session and API failures"
```

### Task 6: Same-Origin Development and Live Playwright Journey

**Files:**
- Modify: `frontend/vite.config.ts`
- Modify: `frontend/playwright.config.ts`
- Create: `frontend/playwright.integration.config.ts`
- Modify: `frontend/e2e/citizen-foundation.spec.ts`
- Create: `frontend/e2e/live-integration.spec.ts`
- Modify: `frontend/package.json`
- Modify: `frontend/package-lock.json`

**Interfaces:**
- Consumes: live backend at `http://127.0.0.1:8080` and frontend at `http://127.0.0.1:4173`.
- Produces: `npm run e2e:integration`, which performs no application API interception.

- [ ] **Step 1: Write the live integration test**

The test must: start anonymous; prove dashboard redirects; request OTP for a unique citizen mobile; enter `123456`; reach the dashboard; reload and remain authenticated; assert at least the backend empty state or backend-sourced application data; inspect browser cookies to prove `AMRS_SESSION` is HttpOnly and `AMRS_CSRF` is readable without printing values; logout; verify both cookies are cleared; and prove dashboard redirects again. Capture console errors and assert none contain OTP or cookie names/values.

- [ ] **Step 2: Run RED against the live stack**

Run:

```powershell
docker compose up --build -d
npm --prefix frontend run e2e:integration
```

Expected: FAIL before the proxy/configuration and live script exist.

- [ ] **Step 3: Add proxy and split mock/live Playwright projects**

Proxy `/api` and `/v3/api-docs` to `VITE_BACKEND_PROXY_TARGET ?? "http://127.0.0.1:8080"` with `changeOrigin: false`. Keep existing deterministic/visual browser coverage fast and isolated through injected mocks or route fixtures; configure the integration project to run only `live-integration.spec.ts`, serially, against the real backend.

- [ ] **Step 4: Run GREEN**

Run:

```powershell
docker compose ps
powershell -File scripts/export-openapi.ps1
npm --prefix frontend run api:check
npm --prefix frontend run e2e:integration
npm --prefix frontend run e2e
```

Expected: Compose services healthy; contract drift clean; live login/reload/logout journey passes; existing desktop/mobile/visual coverage passes.

- [ ] **Step 5: Commit**

```powershell
git add frontend/vite.config.ts frontend/playwright.config.ts frontend/playwright.integration.config.ts frontend/e2e frontend/package.json frontend/package-lock.json
git commit -m "test: prove live citizen browser integration"
```

### Task 7: Security Regression and Full Verification

**Files:**
- Create: `frontend/src/api/http/securityRegression.test.ts`
- Modify: `frontend/package.json`
- Modify if evidence is missing: `backend/src/test/java/com/automarriage/auth/WebAuthenticationApiTest.java`
- Modify if evidence is missing: `backend/src/test/java/com/automarriage/auth/CsrfApiTest.java`

**Interfaces:**
- Consumes: completed frontend/backend integration.
- Produces: `npm run verify:integration`, the single local/CI integration gate.

- [ ] **Step 1: Add security regression assertions**

Prove unsafe requests omit CSRF when no CSRF cookie exists, matching cookie/header is required, session credentials never occur in generated/frontend source or Web Storage calls, logout clears both cookies, and logs/errors exclude OTP, session, CSRF, and authorization values.

- [ ] **Step 2: Run focused security tests**

Run:

```powershell
npm --prefix frontend run test:run -- src/api/http/securityRegression.test.ts
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=WebAuthenticationApiTest,CsrfApiTest' test
```

Expected: PASS; if backend evidence is incomplete, first observe the focused failure, add the narrow test/annotation correction, and rerun.

- [ ] **Step 3: Add the aggregate verification command**

Define `verify:integration` to run API drift, typecheck, lint, all Vitest tests, build, normal Playwright, and live integration Playwright in that order. It may assume Compose is already healthy but must never start or destroy volumes implicitly.

- [ ] **Step 4: Run full backend and frontend verification**

Run:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
npm --prefix frontend run verify:integration
docker compose config --quiet
git diff --check
```

Expected: Maven and npm report zero failures; Compose config and diff checks exit `0`.

- [ ] **Step 5: Commit**

```powershell
git add frontend/package.json frontend/src/api/http/securityRegression.test.ts backend/src/test/java/com/automarriage/auth
git commit -m "test: enforce browser integration security boundaries"
```

### Task 8: Delivery Documentation and Gap Closure

**Files:**
- Modify: `README.md`
- Modify: `frontend/README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-006-frontend-backend-integration/spec.md`
- Create: `specs/dev-006-frontend-backend-integration/context.md`
- Create: `specs/dev-006-frontend-backend-integration/test-plan-dev.md`

**Interfaces:**
- Consumes: exact verification output from Task 7.
- Produces: synchronized DEV-006 status, commands, traceability, and executable GAP-018 closure evidence.

- [ ] **Step 1: Document the integrated local workflow**

Document Compose startup, OpenAPI export/generation, Vite startup, local OTP restriction, unit checks, normal browser checks, live browser checks, and teardown without volume deletion. Explain that the wizard remains unavailable.

- [ ] **Step 2: Create delivery and traceability records**

Record the approved scope and decisions in `spec.md`/`context.md`. Map every new production file and acceptance criterion to focused tests in `test-plan-dev.md`; include the final observed backend, Vitest, Playwright, and live-integration counts rather than projected counts.

- [ ] **Step 3: Synchronize context and GAP-018**

Mark DEV-006 complete and GAP-018 resolved only if Task 7 passed against the live stack. Keep GAP-003 through GAP-017 accurately open/resolved and do not claim the local OTP provider is production-ready.

- [ ] **Step 4: Verify documentation and repository cleanliness**

Run:

```powershell
rg -n -i "TB[D]|TO[DO]|FIX[ME]" README.md frontend/README.md docs/context.md docs/implementation/gaps.md specs/dev-006-frontend-backend-integration
git diff --check
git status --short --branch
```

Expected: placeholder scan returns no matches; diff check exits `0`; status contains only DEV-006 files plus the user's pre-existing `.idea` changes.

- [ ] **Step 5: Commit delivery documentation**

```powershell
git add README.md frontend/README.md docs/context.md docs/implementation/gaps.md specs/dev-006-frontend-backend-integration
git commit -m "docs: synchronize frontend backend integration delivery"
```

## Final Review Gate

Before claiming completion, use `superpowers:verification-before-completion`, rerun Task 7's full verification from a clean application state, inspect the exact output, and report any environmental prerequisites or residual open gaps. Then use `superpowers:requesting-code-review` and address findings before branch integration.
