# Tasks — frontend-01: Frontend Citizen Foundation

> Source: `plan.md`  
> Status legend: `pending` · `done` · `deferred`

## MVP cut

| Include in MVP | Defer |
|---|---|
| React/Vite workspace; Material UI shell; public landing; mocked login/OTP; citizen route protection; dashboard states; coming-soon page; complete English/Telugu; accessibility/responsive/privacy hardening; unit/component/integration/E2E/visual foundations | Real backend/OpenAPI integration; final cookie/CSRF mechanics; application wizard; uploads/OCR; status/corrections/certificate; registrar/admin portals; offline/native mobile |

All included tasks are P1 for this ticket's approved vertical slice. Deferred capabilities receive documentation-only gap tasks and no speculative source markers.

## Phase 1 — Verified frontend workspace (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-01 | Create the Vite React/TypeScript workspace and strict build/test scripts. | `frontend/package.json`, `frontend/index.html`, `frontend/tsconfig.json`, `frontend/tsconfig.app.json`, `frontend/tsconfig.node.json`, `frontend/vite.config.ts`, `frontend/src/main.tsx`, `frontend/src/app/App.tsx` | `npm run typecheck`, `npm test -- --run`, and `npm run build` execute; App smoke test renders a heading. | FE-FND-01,03,15 | pending |
| T-02 | Configure ESLint and test/render setup with DOM matchers and isolated QueryClient helper. | `frontend/eslint.config.js`, `frontend/src/test/setup.ts`, `frontend/src/test/render.tsx`, `frontend/src/app/App.test.tsx` | `npm run lint` passes and the smoke test uses the real App/provider boundary. | FE-FND-01,14,15 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-01 | `App.test.tsx#rendersProviderBackedRouteTree` | pending |
| DT-02 | Independent typecheck/lint/test/build commands | pending |

## Phase 2 — Application shell and localization core (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-03 | Compose Query, Material UI, i18n, and router providers. | `frontend/src/app/providers/AppProviders.tsx`, `frontend/src/app/providers/AppProviders.test.tsx`, `frontend/src/app/theme.ts` | Provider integration test proves theme, query client, and translation function are available. | FE-FND-02,03,11 | pending |
| T-04 | Define the delivered route tree and focus-on-navigation layout. | `frontend/src/app/router/router.tsx`, `frontend/src/app/router/router.test.tsx`, `frontend/src/components/layout/AppLayout.tsx`, `frontend/src/components/navigation/FocusOnNavigation.tsx` | `/`, `/login`, `/verify-otp`, `/citizen/dashboard`, `/citizen/applications/new`, and fallback resolve; route changes focus the page heading. | FE-FND-03,04,05,09,10 | pending |
| T-05 | Initialize i18n with English/Telugu key parity enforcement and locale persistence limited to language. | `frontend/src/i18n/index.ts`, `frontend/src/i18n/resources/en.ts`, `frontend/src/i18n/resources/te.ts`, `frontend/src/i18n/i18n.test.ts` | Resource key sets are identical, `en`/`te` switch correctly, and only the locale preference is persisted. | FE-FND-11,13 | pending |
| T-06 | Add accessible global error recovery and language switching. | `frontend/src/components/feedback/AppErrorBoundary.tsx`, `frontend/src/components/feedback/AppErrorBoundary.test.tsx`, `frontend/src/components/navigation/LanguageSwitcher.tsx`, `frontend/src/components/navigation/LanguageSwitcher.test.tsx` | Render errors show safe localized recovery with heading focus; language switch works by keyboard in both locales. | FE-FND-10,11,13 | pending |
| T-07 | Implement the responsive localized landing page. | `frontend/src/features/public/LandingPage.tsx`, `frontend/src/features/public/LandingPage.test.tsx` | English/Telugu landing renders semantic headings and login CTA without horizontal overflow at 320px. | FE-FND-04,10,11 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-03 | Provider composition and theme/query/i18n availability | pending |
| DT-04 | Delivered route resolution and focus restoration | pending |
| DT-05 | English/Telugu key parity and locale-only persistence | pending |
| DT-06 | Safe error boundary and accessible language switcher | pending |
| DT-07 | Landing semantics and responsive CTA | pending |

## Phase 3 — Service ports, errors, and mocks (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-08 | Define frontend authentication/dashboard ports and display models. | `frontend/src/api/services.ts`, `frontend/src/api/services.contract.test.ts` | Type/contract test shows mock adapters satisfy the documented ports without exporting backend DTO claims. | FE-FND-12,13 | pending |
| T-09 | Normalize service failures and sanitize correlation references. | `frontend/src/api/normalizeServiceError.ts`, `frontend/src/api/normalizeServiceError.test.ts` | All eight categories map; unsafe/raw IDs and bodies never reach the result. | FE-FND-06,13 | pending |
| T-10 | Create deterministic MSW fixtures, scenario selection, handlers, and test lifecycle. | `frontend/src/mocks/fixtures.ts`, `frontend/src/mocks/scenarios.ts`, `frontend/src/mocks/handlers.ts`, `frontend/src/mocks/server.ts`, `frontend/src/mocks/handlers.test.ts`, `frontend/src/test/setup.ts` | All ten contract scenarios are selectable and deterministic; fixture data is synthetic. | FE-FND-04–08,12–14 | pending |
| T-11 | Add the mock-backed service adapter with opaque session semantics. | `frontend/src/api/mockServices.ts`, `frontend/src/api/mockServices.test.ts` | Request OTP, verify OTP, session, logout, and dashboard calls use ports, cancellation, and normalized errors without returning credentials. | FE-FND-04–08,12,13 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-08 | Port conformance | pending |
| DT-09 | Error normalization/security | pending |
| DT-10 | Declared MSW scenarios | pending |
| DT-11 | Mock service behavior and opaque session | pending |

## Phase 4 — Citizen authentication journey (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-12 | Implement mobile-number schema and accessible login page. | `frontend/src/features/authentication/loginSchema.ts`, `frontend/src/features/authentication/loginSchema.test.ts`, `frontend/src/features/authentication/LoginPage.tsx`, `frontend/src/features/authentication/LoginPage.test.tsx` | Valid mobile normalizes; invalid input announces localized errors; one pending OTP request is possible; failures recover without leaking the number. | FE-FND-04,06,10,11,13 | pending |
| T-13 | Implement OTP schema and verification page with safe challenge state. | `frontend/src/features/authentication/otpSchema.ts`, `frontend/src/features/authentication/otpSchema.test.ts`, `frontend/src/features/authentication/VerifyOtpPage.tsx`, `frontend/src/features/authentication/VerifyOtpPage.test.tsx` | Keyboard/paste works; missing challenge returns to login; pending is single-submit; success replace-navigates; OTP never leaks. | FE-FND-04,06,10,11,13 | pending |
| T-14 | Implement session query/mutations with approved retry and invalidation rules. | `frontend/src/features/authentication/authQueries.ts`, `frontend/src/features/authentication/authQueries.test.ts` | Login/OTP/logout never auto-retry; successful verification/logout invalidates relevant session/dashboard state. | FE-FND-05,06,13 | pending |
| T-15 | Implement protected citizen route states and role handling. | `frontend/src/features/authentication/ProtectedCitizenRoute.tsx`, `frontend/src/features/authentication/ProtectedCitizenRoute.test.tsx` | Loading is named; anonymous/expired replace-route to login; citizen renders outlet; wrong role sees access denied. | FE-FND-05,07,10,11,13 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-12 | Mobile schema/login keyboard, validation, pending, error, success | pending |
| DT-13 | OTP schema/page paste, challenge, pending, error, success, leakage | pending |
| DT-14 | Query retry/invalidation policy | pending |
| DT-15 | Protected route session/role states | pending |

## Phase 5 — Dashboard and coming-soon boundary (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-16 | Map dashboard results to minimized, prioritized presentation items. | `frontend/src/features/dashboard/dashboardMapper.ts`, `frontend/src/features/dashboard/dashboardMapper.test.ts` | Output contains only approved fields; action-required items lead; unknown internal statuses are safely presented. | FE-FND-08,13 | pending |
| T-17 | Implement reusable localized dashboard status/summary presentations. | `frontend/src/features/dashboard/ApplicationSummary.tsx`, `frontend/src/features/dashboard/ApplicationSummary.test.tsx`, `frontend/src/components/feedback/StatusChip.tsx`, `frontend/src/components/feedback/StatusChip.test.tsx` | Status and next action remain understandable without color in English/Telugu. | FE-FND-08,10,11 | pending |
| T-18 | Implement all dashboard asynchronous/data states. | `frontend/src/features/dashboard/DashboardPage.tsx`, `frontend/src/features/dashboard/DashboardPage.test.tsx` | Loading, empty, populated, action-required, error, and retry states render with defined precedence and no blank screen. | FE-FND-07,08,10,11 | pending |
| T-19 | Implement the localized accessible new-application coming-soon page. | `frontend/src/features/public/ComingSoonPage.tsx`, `frontend/src/features/public/ComingSoonPage.test.tsx` | Dashboard CTA routes here; page clearly says the wizard is unavailable and provides a dashboard return action in both languages. | FE-FND-09–11 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-16 | Dashboard privacy mapping and action priority | pending |
| DT-17 | Status/summary semantics independent of color | pending |
| DT-18 | Dashboard state precedence and retry | pending |
| DT-19 | Coming-soon honesty, routing and localization | pending |

## Phase 6 — Cross-cutting hardening (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-20 | Add whole-route axe coverage in both languages and fix violations. | `frontend/src/test/accessibility.test.tsx`, delivered components as required | Every delivered stable screen/state has no automated axe violations in English/Telugu; any exception has explicit evidence/owner. | FE-FND-06,07,09–11,14,15 | pending |
| T-21 | Add responsive component/browser assertions for 320/768/1024 layouts. | `frontend/src/test/responsive.test.tsx`, delivered styles/theme as required | No clipped primary action or horizontal page overflow; headings/forms/cards remain usable at target widths. | FE-FND-10,11 | pending |
| T-22 | Add sensitive-data leakage guards for storage, URL, console, and normalized errors. | `frontend/src/test/privacy.test.ts`, `frontend/src/api/normalizeServiceError.ts`, affected auth code | Tests fail if mobile, OTP, credential-like fields, or raw body enter forbidden sinks. | FE-FND-13 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-20 | Whole-route axe matrix | pending |
| DT-21 | Target-width layout guards | pending |
| DT-22 | Storage/URL/console/error privacy guards | pending |

## Phase 7 — Browser and visual coverage (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-23 | Configure Playwright and implement mocked citizen journey/session/privacy E2E. | `frontend/playwright.config.ts`, `frontend/e2e/citizen-foundation.spec.ts`, `frontend/e2e/sensitive-data.spec.ts` | Production preview passes the citizen journey at target viewports; anonymous/expired and leakage cases pass. | FE-FND-04–11,13–15 | pending |
| T-24 | Configure Storybook critical states and intentional visual regression. | `frontend/.storybook/main.ts`, `frontend/.storybook/preview.tsx`, feature `*.stories.tsx`, `frontend/e2e/visual-regression.spec.ts` | Critical landing/auth/dashboard/coming-soon states render in English/Telugu and approved visual baselines compare without blanket updates. | FE-FND-02,07,09–11,14,15 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-23 | Playwright journey, session and privacy | pending |
| DT-24 | Storybook state inventory and visual comparisons | pending |

## Phase 8 — Quality and documentation closure (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| T-25 | Finalize independent quality scripts and CI-friendly aggregate verification. | `frontend/package.json`, `frontend/README.md` | Documented commands independently run typecheck, lint, unit/component/a11y, build, E2E, Storybook, and visual checks. | FE-FND-14,15 | pending |
| T-26 | Synchronize Dev test statuses and add QA execution-evidence placeholders owned by verify, not fake results. | `specs/frontend-01-frontend/test-plan-dev.md`, `specs/frontend-01-frontend/test-plan-qa.md` | Every implemented type/test row is `done` only with fresh evidence; no planned row is silently omitted. | FE-FND-14,15 | pending |
| T-27 | Record the explicit backend convergence gap and update frontend documentation inventory. | `docs/implementation/gaps.md`, `frontend/README.md`, `specs/frontend-01-frontend/context.md` | Gap names backend/OpenAPI/cookie-CSRF integration as future work without a source `TODO`; README explains mocks, locales, routes, tests, and security boundary. | FE-FND-12,13–15 | pending |

### Tests for this group

| ID | Test focus | Status |
|---|---|---|
| DT-25 | Fresh aggregate and independent command evidence | pending |
| DT-26 | Dev map matches real production/test inventory | pending |

## Deferred / gap tasks

| ID | Task | File(s) | Acceptance | AC ref | Status |
|---|---|---|---|---|---|
| G-01 | Record backend/OpenAPI/HttpOnly-cookie/CSRF convergence dependency; do not implement it. | `docs/implementation/gaps.md` | Gap has explicit scope and future resolution condition; no backend file or speculative wire contract changes. | FE-FND-12,13 | deferred |
| G-02 | Record later citizen wizard and post-dashboard capabilities; do not scaffold placeholder feature modules beyond coming-soon. | `docs/implementation/gaps.md` | Deferred journeys remain outside source and are traceable to FE-MVP-01. | FE-MVP-01 | deferred |
| G-03 | Record registrar/admin delivery as a separate role capability. | `docs/implementation/gaps.md` | No registrar/admin source route is introduced in this ticket. | FE-MVP-02 | deferred |

## Parallel opportunities

- Within Phase 2, T-05 and T-06 can proceed after T-03 interfaces stabilize, but both touch provider behavior and must merge before T-07.
- Within Phase 3, T-09 can proceed independently of T-08; T-10 and T-11 depend on both contracts.
- T-12 and T-13 can proceed in parallel after T-08–T-11 and shared auth-query signatures are locked.
- T-16 and T-19 can proceed in parallel; T-17/T-18 depend on T-16.
- T-20, T-21, and T-22 are independent audits after all delivered pages exist.
- T-23 and T-24 can proceed in parallel after Phase 6.

## Dependencies

- Phase 2 is blocked on the verified workspace in Phase 1.
- Phase 3 is blocked on provider/test setup and the approved frontend contracts.
- Phase 4 is blocked on service ports, safe errors, and deterministic handlers.
- Phase 5 is blocked on authenticated routing and dashboard service behavior.
- Phase 6 is blocked on all delivered screens/states.
- Phase 7 is blocked on the hardened application and production preview build.
- Phase 8 is blocked on all tests/source being final enough for truthful status and documentation sync.

## AC coverage audit

Every active FE-FND-01 through FE-FND-15 appears in at least one T-task. Deferred FE-MVP-01/02 appear only in G-tasks and are not mixed into the MVP implementation.

