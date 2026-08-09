# QA / SDET Test Plan — frontend-01 Frontend Citizen Foundation

**Track:** `--tests=qa` (selected as part of `both`)  
**Home:** `specs/frontend-01-frontend/test-plan-qa.md`  
**Inputs:** approved ticket requirements/spec and `contracts.md`; no backend OpenAPI/error catalog exists for this frontend-only slice.

## Scope / functional area

Black-box verification of the responsive English/Telugu citizen journey from landing through mocked login/OTP to the protected dashboard and coming-soon boundary. Backend integration is excluded.

## Related ACs

| AC ID | Test case ID | Type | Description | Status |
|---|---|---|---|---|
| FE-FND-01 | TC-QA-FE-001 | build | Production build and route chunks compile from the feature-oriented application. | planned |
| FE-FND-02 | TC-QA-FE-002 | component/manual | Delivered controls use consistent Material UI theme primitives without inaccessible custom substitutes. | planned |
| FE-FND-03 | TC-QA-FE-003 | integration | Router, query, form validation, configuration, and localization providers operate together from application bootstrap. | planned |
| FE-FND-04 | TC-QA-FE-004 | e2e | Citizen navigates landing → login → OTP → dashboard using successful mock scenarios. | planned |
| FE-FND-04 | TC-QA-FE-005 | e2e | Refresh/back behavior does not expose OTP or create an invalid authenticated route state. | planned |
| FE-FND-05 | TC-QA-FE-006 | e2e | Anonymous access to `/citizen/dashboard` is replace-routed to login. | planned |
| FE-FND-05 | TC-QA-FE-007 | integration | Expired session clears protected query state and returns to login with a safe allow-listed return path. | planned |
| FE-FND-05 | TC-QA-FE-008 | integration | Non-citizen role receives access denied and cannot render citizen dashboard data. | planned |
| FE-FND-06 | TC-QA-FE-009 | component/accessibility | Login validation, labels, instructions, error announcements, and focus order work by keyboard. | planned |
| FE-FND-06 | TC-QA-FE-010 | component/accessibility | OTP supports keyboard/paste, hides sensitive values from URLs/log output, and focuses recoverable errors. | planned |
| FE-FND-06 | TC-QA-FE-011 | integration | Pending login/OTP disables duplicate submission and mutations do not auto-retry. | planned |
| FE-FND-06 | TC-QA-FE-012 | integration | Network, timeout, rate-limit, invalid OTP, and unknown failures map to localized recoverable messages. | planned |
| FE-FND-07 | TC-QA-FE-013 | component/visual | Dashboard initial loading and delayed states are named, accessible, and not blank. | planned |
| FE-FND-07 | TC-QA-FE-014 | component/visual | Empty dashboard provides useful guidance and Start new application action. | planned |
| FE-FND-07 | TC-QA-FE-015 | component/visual | Populated, action-required, and recoverable-error states render with correct precedence. | planned |
| FE-FND-08 | TC-QA-FE-016 | component/privacy | Summary exposes only number, type, appropriate names, status, update time, and next action; action-required items lead. | planned |
| FE-FND-09 | TC-QA-FE-017 | e2e/accessibility | Start new application opens the accessible localized coming-soon page and does not imply wizard completion. | planned |
| FE-FND-10 | TC-QA-FE-018 | responsive/accessibility | Citizen journey works at 320px, 768px, and 1024px with no clipped controls or horizontal page overflow. | planned |
| FE-FND-10 | TC-QA-FE-019 | accessibility/manual | Automated axe plus manual keyboard/screen-reader review validates semantics, focus, headings, dialogs, contrast, and non-color cues. | planned |
| FE-FND-11 | TC-QA-FE-020 | localization/e2e | Every delivered screen/state switches between complete English and Telugu content with correct Unicode rendering. | planned |
| FE-FND-11 | TC-QA-FE-021 | localization | English/Telugu resources have identical delivered key sets and components expose no inline user-visible copy. | planned |
| FE-FND-12 | TC-QA-FE-022 | contract/integration | UI consumes service ports under all mock scenarios; no screen depends on mock wire shapes or duplicated backend DTOs. | planned |
| FE-FND-13 | TC-QA-FE-023 | security/privacy | Storage, URL, console, telemetry, and rendered errors contain no mobile number, OTP, token/cookie, or raw service body. | planned |
| FE-FND-14 | TC-QA-FE-024 | process | Unit/component/integration/accessibility/E2E/visual suites and intentional baseline review are present and runnable. | planned |
| FE-FND-15 | TC-QA-FE-025 | verification | Typecheck, lint, tests, build, accessibility, Playwright smoke, and visual-regression commands report independently. | planned |

## Suite outline

```text
qa/
  smoke/
    public-authenticated-citizen-journey
  authentication/
    validation-and-keyboard
    pending-and-recovery
    session-expiry-and-role-protection
  dashboard/
    loading-empty-populated-error
    action-required-priority-and-privacy
  localization/
    english-telugu-key-parity
    route-and-state-copy
  accessibility/
    automated-axe
    manual-keyboard-screen-reader
  responsive/
    mobile-tablet-desktop
  security/
    sensitive-data-leakage
  visual/
    critical-screen-states-en-te
```

## Environments

- Local development and CI use deterministic typed mock-service scenarios with fixed time, locale, and fixture selection.
- Playwright covers Chromium at all three target widths; CI/browser policy expands to Firefox/WebKit for critical journey smoke coverage.
- Manual checks cover current Android Chrome and keyboard/screen-reader behavior on a supported desktop browser.
- Backend-connected environments are deferred to the integration/convergence ticket.

## Entry / exit criteria

Entry:

- Approved spec, design, frontend port/error contracts, and deterministic mock scenarios exist.
- English and Telugu content is product-reviewable.

Exit:

- All 25 planned cases have evidence or an explicit owned deferral/gap.
- Every active AC has at least one passing case.
- Critical journey, accessibility automation, typecheck, lint, build, and security/privacy checks pass.
- Visual changes are intentionally accepted; no unexplained baseline update is allowed.

## Contract coverage notes

- There is intentionally no backend `operationId` or backend error-code assertion in this ticket.
- TC-QA-FE-022 validates the frontend service-port contract and adapter isolation.
- TC-QA-FE-012 validates every frontend normalized error category.
- Backend OpenAPI and error-code compatibility tests are mandatory in the later convergence ticket.

## Manual / exploratory

- Telugu readability, wrapping, fallback-font behavior, and mixed numeric content at 320px.
- Slow/unstable network during login, OTP, route changes, dashboard loading, and retry.
- Browser back/refresh around OTP and authenticated/expired session boundaries.
- Zoom to 200%, text spacing overrides, reduced motion, high contrast, screen-reader landmark/heading navigation.
- Confirm action-required emphasis remains understandable without color.

## Risks / deferred items

- Real cookie, CSRF, backend rate-limit, correlation ID, and OpenAPI compatibility behavior are deferred to convergence.
- Government-approved Telugu legal/product copy review may require later text corrections; this slice still supplies complete working translations.
- Exact government browser policy may expand the initial matrix.
