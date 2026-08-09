# Frontend Citizen Foundation Requirements

status: reviewed engineering baseline
source: `docs/proposals/Frontend Web Product Requirements Document.md`
ticket: `frontend-01`
approved-slice: citizen vertical slice

## Objective

Establish the production-oriented React web foundation and deliver the first citizen journey from the public landing page through mobile-number authentication and OTP verification to the citizen dashboard. This is the first vertical slice of the broader frontend MVP; it does not deliver the marriage-application wizard.

## Acceptance criteria

| AC ID | Requirement |
|---|---|
| FE-FND-01 | A React and TypeScript application builds with Vite and uses a feature-oriented source structure. |
| FE-FND-02 | Material UI provides the accessible MVP component foundation; the slice does not create a bespoke design system. |
| FE-FND-03 | The application establishes React Router, TanStack Query, React Hook Form with Zod, centralized configuration, and localization infrastructure. |
| FE-FND-04 | Public routes `/`, `/login`, and `/verify-otp` support the journey from landing to authenticated citizen access. |
| FE-FND-05 | `/citizen/dashboard` is role-protected and unauthorized or expired sessions return the user to an appropriate authentication flow. |
| FE-FND-06 | Login and OTP forms support keyboard operation, accessible labels and errors, pending-state duplicate prevention, and recoverable API failures. |
| FE-FND-07 | The citizen dashboard represents initial loading, populated, empty, error, and citizen-action-required states without a blank screen. |
| FE-FND-08 | Dashboard application summaries expose only useful fields: application number, type, relevant names, status, last update, and next action. |
| FE-FND-09 | A prominent Start new application action is present, but the application wizard is explicitly deferred and must not imply that an unavailable flow is complete. |
| FE-FND-10 | The citizen journey is usable from 320px upward and meets the slice's WCAG 2.2 AA foundations, including semantic HTML, focus management, visible focus, contrast, and non-color status cues. |
| FE-FND-11 | User-visible text uses translation keys and this slice supplies complete English and Telugu content for its delivered screens and states. |
| FE-FND-12 | API access is generated or generation-ready from backend OpenAPI; feature code does not manually duplicate backend DTOs. |
| FE-FND-13 | Authentication does not place long-lived sensitive credentials in insecure browser storage, URLs, logs, analytics, or error telemetry. The final cookie/token and CSRF contract must follow the backend contract established during design/contracts. |
| FE-FND-14 | Both test tracks cover the slice: unit/component/integration/accessibility tests plus Playwright journey and visual-regression foundations. |
| FE-FND-15 | Typecheck, lint, tests, build, automated accessibility checks, Playwright smoke coverage, and the visual-regression baseline are runnable verification gates. |

## Constraints and behavior pins

- The backend remains Java 21 and Spring Boot REST APIs.
- Development OTP behavior is prototype-only and must not be represented as production authentication.
- Registrar authority and certificate legality remain backend-controlled; the frontend must not imply autonomous approval or legal issuance.
- No sensitive identity, OTP, token, or document values may be written to browser console or telemetry.
- Current Chrome, Edge, Firefox, Safari, and Android Chrome are the initial browser targets.

## Explicit exclusions

- Bride, groom, marriage, witness, document, review, declaration, submission, status, correction, and certificate flows.
- Registrar and administration experiences.
- Upload, camera, OCR, PDF preview, and certificate-generation functionality.
- Offline-first behavior, native mobile applications, complex animation, and extensive analytics.
- Production identity-provider selection or invented authentication endpoints not supplied by backend contracts.
