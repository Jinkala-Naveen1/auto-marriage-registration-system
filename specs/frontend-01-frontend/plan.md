# Plan — frontend-01: Frontend Citizen Foundation

> Source: approved `spec.md`, `design.md`, `research.md`, `contracts.md`, and both test plans  
> Status: complete

## Goal

Deliver a frontend-only React/TypeScript/Vite citizen vertical slice from landing through mocked login/OTP to a protected citizen dashboard and localized coming-soon page, with secure adapter boundaries and runnable quality gates.

## Architecture

The application uses feature-owned pages and query/form logic behind an application provider/router shell. Typed frontend service ports isolate TanStack Query consumers from deterministic MSW adapters now and a generated OpenAPI adapter later. Material UI, English/Telugu resources, safe HttpOnly-cookie semantics, and layered automated tests are established as cross-cutting foundations.

## Tech stack

React, TypeScript, Vite, React Router, TanStack Query, React Hook Form, Zod, Material UI, i18next/react-i18next, Mock Service Worker, Vitest, React Testing Library, axe integration, Playwright, and Storybook/Playwright visual coverage.

## Global constraints

- Frontend-only: do not modify backend code or invent OpenAPI paths, operation IDs, wire DTOs, backend error strings, cookie attributes, or CSRF mechanics.
- Production session target is an HttpOnly cookie; frontend code must never read or persist an authentication credential.
- Complete English and Telugu content is required for every delivered screen and state.
- Citizen workflow supports 320px+, with verification at 320px, 768px, and 1024px.
- Material UI is the MVP primitive foundation; no bespoke design system.
- User-visible copy comes only from translation resources.
- Mobile number, OTP, credential data, raw service bodies, and sensitive identity/application values do not enter URLs, browser storage, console, analytics, or telemetry.
- Login/OTP mutations never auto-retry; safe reads use bounded retry and explicit recovery.
- Every implementation unit follows test-first red/green/refactor and updates the Dev type-to-test map from `planned` to `done` only with fresh evidence.

## Planned file structure

```text
frontend/
  package.json                         scripts and dependency boundary
  vite.config.ts                      Vite + Vitest configuration
  tsconfig*.json                      strict browser/tooling TypeScript projects
  eslint.config.js                    lint and privacy-sensitive rules
  playwright.config.ts                browser/viewport projects
  .storybook/                         visual component harness
  src/
    app/                              bootstrap, providers, router, configuration
    api/                              service ports, HTTP boundary, error normalization
    components/                       domain-neutral form/feedback/layout/navigation
    features/public/                  landing and coming-soon
    features/authentication/          login, OTP, session and protected route
    features/dashboard/               display mapping, cards/lists and page states
    i18n/                             initialization plus English/Telugu resources
    mocks/                            deterministic MSW handlers/scenarios
    test/                             render, query, axe and fixture helpers
  e2e/                                journey, security and visual browser tests
```

Each feature keeps its schema, query/mutation hooks, page, focused components, stories, and tests together. `api/` never imports React; features never import mock handlers or future transport DTOs.

## Pins check (gate)

| Pin from `docs/context.md` | Applies? | Honored how |
|---|---|---|
| No legally valid certificate without explicit authorized registrar action/approved infrastructure | Yes | No certificate or registrar action exists in the slice; copy never implies legal issuance. |
| Development OTP `123456` is prototype-only | Yes | Mock OTP is clearly development/test behavior, configured outside production copy, and not presented as production authentication. |
| Bearer tokens remain process-local; persisted identity does not make sessions durable | Yes | Frontend does not integrate the bearer prototype or persist tokens; it models the approved future HttpOnly-cookie boundary opaquely. |
| Application PUT requires quoted numeric `If-Match` with 428/400/409 behavior | No | No application read/update or wizard operation is implemented. |
| Production requirements preserve human authority over approval/rejection | Yes | Registrar decisions are absent and no mock/dashboard action changes legal state. |

**Result:** PASS — no phase contradicts current behavior pins.

## Summary

Work proceeds in eight independently reviewable phases: verified toolchain; shared app system; frontend ports/mocks; authentication; dashboard/public boundary; localization/accessibility hardening; browser/visual coverage; and final quality/documentation closure. Each phase produces working software and tests before the next depends on it.

## Phase breakdown

### Phase 1: Verified frontend workspace

- Produces: `frontend/` Vite React/TypeScript workspace, strict configuration, linting, Vitest/RTL setup, basic App render, and independent scripts for typecheck/lint/unit/build.
- Depends on: approved spec/design and a supported local Node/package-manager runtime discovered before dependency installation.
- Covers: FE-FND-01 and the base of FE-FND-15.
- Test-first evidence: bootstrap test fails before App exists, then passes; all four scripts run independently.
- Risks / open questions: exact compatible package versions are locked from the selected package manager during implementation, not guessed in documentation.

### Phase 2: Application shell, theme, routing, and localization core

- Produces: provider composition, Material UI theme/tokens, route tree, global layout/error boundary, focus-on-navigation behavior, i18n initialization, complete shared English/Telugu resources, language switcher, and public landing skeleton.
- Depends on: Phase 1.
- Covers: FE-FND-02, FE-FND-03, FE-FND-10, and localization infrastructure for FE-FND-11.
- Test-first evidence: provider/router/language/error-boundary tests and initial axe assertions.
- Risks / open questions: Telugu font fallback and wrapping require browser visual review; no external font dependency is required for correctness.

### Phase 3: Typed service ports, safe errors, and deterministic mocks

- Produces: authentication/dashboard service interfaces, display types, normalized safe errors, HTTP adapter seam, MSW lifecycle, and all declared deterministic scenarios.
- Depends on: Phases 1–2 and `contracts.md`.
- Covers: FE-FND-12, FE-FND-13, and mock support for FE-FND-04–08.
- Test-first evidence: contract/type tests, error sanitizer tests, handler scenario tests, and sensitive-value negative assertions.
- Risks / open questions: mock shapes must remain local view fixtures; they may not be exported or documented as backend DTOs.

### Phase 4: Citizen authentication journey

- Produces: login/OTP schemas, pages, accessible forms, challenge navigation, session query/mutations, protected citizen route, loading/forbidden/expired behavior, and full English/Telugu authentication copy.
- Depends on: Phases 2–3.
- Covers: FE-FND-04, FE-FND-05, FE-FND-06, FE-FND-11, and FE-FND-13.
- Test-first evidence: schema unit tests; page keyboard/paste/pending/error/success tests; query retry/invalidation tests; protected-route integration tests.
- Risks / open questions: development OTP must be supplied only through mock configuration/instructions and never displayed as production assurance.

### Phase 5: Citizen dashboard and deferred-wizard boundary

- Produces: dashboard mapper, status/next-action presentation, loading/empty/populated/action-required/error states, Start new application navigation, coming-soon page, and complete English/Telugu dashboard/public copy.
- Depends on: Phases 2–4.
- Covers: FE-FND-07, FE-FND-08, FE-FND-09, FE-FND-10, and FE-FND-11.
- Test-first evidence: mapper privacy/priority tests, all page-state component tests, coming-soon route test, and local visual stories.
- Risks / open questions: fixtures use invented people/application examples only and must contain no real PII.

### Phase 6: Accessibility, responsive, localization, and privacy hardening

- Produces: full delivered-route axe suite, keyboard/focus verification, 320/768/1024 responsive fixes, English/Telugu key parity enforcement, Unicode/wrapping checks, and automated storage/console/URL leak guards.
- Depends on: Phases 2–5.
- Covers: FE-FND-10, FE-FND-11, FE-FND-13, and the accessibility/privacy portions of all feature ACs.
- Test-first evidence: failing whole-route audits/key-parity/leak checks before focused fixes, followed by full component suite evidence.
- Risks / open questions: automated accessibility does not replace the QA plan's manual screen-reader/keyboard review.

### Phase 7: Browser journeys, Storybook, and visual regression

- Produces: Playwright projects, mocked citizen smoke journey, anonymous/expired/session security cases, target viewport coverage, Storybook critical states, and reviewed English/Telugu visual baselines.
- Depends on: Phases 3–6.
- Covers: FE-FND-04–11, FE-FND-13, FE-FND-14, and browser portions of FE-FND-15.
- Test-first evidence: browser tests demonstrate missing behavior or baseline before implementation/configuration, then pass against production build/preview.
- Risks / open questions: visual baselines are intentionally reviewed; blanket snapshot updates are prohibited.

### Phase 8: Quality-gate and documentation closure

- Produces: final independent verification scripts/CI entrypoint, completed Dev type-to-test statuses, QA evidence links, README run/development/mock/localization guidance, Storybook inventory, gap-register entry for deferred backend convergence, and clean production build.
- Depends on: all prior phases.
- Covers: FE-FND-14 and FE-FND-15 and confirms every earlier AC.
- Test-first evidence: fresh full-suite output for typecheck, lint, unit/component/accessibility, build, E2E, and visual commands.
- Risks / open questions: real backend integration remains an explicit future gap, not a code `TODO` or partially implemented adapter.

## Dependency sequence

```mermaid
flowchart LR
    P1[1 Workspace] --> P2[2 App shell]
    P2 --> P3[3 Ports and mocks]
    P3 --> P4[4 Authentication]
    P4 --> P5[5 Dashboard]
    P5 --> P6[6 Hardening]
    P6 --> P7[7 Browser and visual]
    P7 --> P8[8 Closure]
```

## Gap-marker policy

- No `TODO` or `MISSING` marker is expected in shipped source for this approved slice.
- Backend convergence is recorded as an explicit documentation gap with owner/status at Phase 8; no speculative generated adapter is scaffolded.
- Any newly discovered unimplemented active AC must stop the phase or be recorded with its AC ID and owner in `docs/implementation/gaps.md`; it cannot be silently deferred.

## AC-to-phase coverage

| AC | Phase(s) |
|---|---|
| FE-FND-01 | 1, 8 |
| FE-FND-02 | 2, 5, 7 |
| FE-FND-03 | 1, 2 |
| FE-FND-04 | 3, 4, 7 |
| FE-FND-05 | 3, 4, 7 |
| FE-FND-06 | 3, 4, 6 |
| FE-FND-07 | 3, 5, 6, 7 |
| FE-FND-08 | 3, 5, 6 |
| FE-FND-09 | 2, 5, 7 |
| FE-FND-10 | 2, 4–7 |
| FE-FND-11 | 2, 4–7 |
| FE-FND-12 | 3, 8 |
| FE-FND-13 | 3, 4, 6, 7 |
| FE-FND-14 | 1, 4–8 |
| FE-FND-15 | 1, 6–8 |

