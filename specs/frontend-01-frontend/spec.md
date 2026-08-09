# Spec: frontend-01 — Frontend Citizen Foundation

status: approved
type: greenfield
ticket: frontend-01
opened: 2026-08-09

## References

prd: `docs/requirements/functional-areas/Frontend Citizen Foundation Requirements.md`
solution-doc: `docs/proposals/Frontend Web Product Requirements Document.md`
--tests: both
--threshold: 95

## Scope

### Delivery slice

- **This ticket delivers:** A React/TypeScript/Vite web foundation and one complete citizen vertical slice from landing through mobile login and OTP verification to the citizen dashboard, with responsive, accessibility, localization, API-client, security, and automated-test foundations.
- **Hard dependencies:** None for frontend-only development with deterministic mocks. Production integration depends on the separately developed Spring Boot backend and its authoritative OpenAPI and HttpOnly-cookie session contract.
- **Enables later:** Citizen application wizard slices, uploads/OCR, application tracking and corrections, certificates, registrar workflows, and administration.
- **Persistence mode:** `flow-forward` — this ticket creates the web capability and its first durable HLD/LLD baseline.

### In scope

- FE-FND-01 through FE-FND-03: application and shared-platform foundation.
- FE-FND-04 through FE-FND-06: public authentication journey and citizen route protection.
- FE-FND-07 through FE-FND-09: useful citizen dashboard states and honest new-application affordance.
- FE-FND-10 and FE-FND-11: responsive, accessibility, and localization foundations.
- FE-FND-12 and FE-FND-13: contract-led API access and secure authentication boundaries.
- FE-FND-14 and FE-FND-15: QA and Dev test tracks and executable verification gates.

### Out of scope

- The marriage-application wizard and every post-dashboard citizen workflow; these require later vertical slices.
- Registrar and administration portals; these require separate role-focused slices.
- Documents, camera, OCR, PDF preview, and legal certificate generation or signing.
- Inventing backend endpoints, DTOs, or production authentication behavior where an authoritative contract does not exist.
- Native mobile, offline-first behavior, complex animation, or broad analytics.

## Acceptance criteria

| AC ID | Statement | Status | Notes |
|---|---|---|---|
| FE-FND-01 | A React and TypeScript application builds with Vite and follows a feature-oriented source structure. | active | Establishes the web application root and feature boundaries. |
| FE-FND-02 | Material UI supplies accessible MVP primitives without a bespoke design system. | active | Theme/tokens and thin shared wrappers are permitted. |
| FE-FND-03 | Routing, query, forms/validation, configuration, and localization providers are established. | active | React Router, TanStack Query, React Hook Form, and Zod are the approved baseline. |
| FE-FND-04 | `/`, `/login`, and `/verify-otp` implement the mocked public-to-authenticated citizen journey. | active | Real backend integration is deferred; OTP behavior must remain clearly environment-appropriate. |
| FE-FND-05 | `/citizen/dashboard` is citizen-role protected and handles unauthorized or expired sessions. | active | Exact session behavior depends on the approved backend contract. |
| FE-FND-06 | Login and OTP forms are accessible, prevent duplicate pending submissions, and expose recoverable errors. | active | Error responses include safe correlation references when supplied. |
| FE-FND-07 | The dashboard has loading, populated, empty, error, and action-required states. | active | No blank asynchronous state is acceptable. |
| FE-FND-08 | Dashboard summaries contain only the required useful fields and emphasize the next citizen action. | active | Avoid unnecessary PII. |
| FE-FND-09 | Start new application is prominent and routes to an explicit, accessible coming-soon page without presenting the deferred wizard as implemented. | active | The boundary is replaced by the real wizard route in a later slice. |
| FE-FND-10 | The slice works from 320px upward and implements WCAG 2.2 AA foundations. | active | Includes keyboard, focus, semantics, contrast, labels, errors, and non-color cues. |
| FE-FND-11 | User-visible strings use translation keys and complete English and Telugu content is supplied for every delivered screen and state. | active | Unicode rendering and language switching are verified in this slice. |
| FE-FND-12 | Frontend service boundaries are generation-ready for the future backend OpenAPI client and are not manually duplicated throughout features. | active | This frontend-only ticket uses deterministic mocks and must not invent the parallel backend contract. |
| FE-FND-13 | Sensitive authentication data is excluded from insecure storage, URLs, logs, analytics, and telemetry. | active | Cookie/token and CSRF choices require the backend contract. |
| FE-FND-14 | Unit, component, integration, accessibility, Playwright journey, and visual-regression foundations cover the slice. | active | Both QA and Dev tracks are selected. |
| FE-FND-15 | Typecheck, lint, tests, build, accessibility, Playwright smoke, and visual-regression gates are runnable. | active | Verification records pass/fail evidence rather than assuming success. |
| FE-MVP-01 | Application wizard through certificate availability. | deferred | Split into later citizen vertical slices. |
| FE-MVP-02 | Registrar and administration experiences. | deferred | Split into later role-specific tickets. |

## Impact flags

no-structural-change: false
no-api-change: false

The new web application, feature boundaries, shared providers, route protection, and test harness require structural design. Authentication and dashboard integration consume backend APIs and therefore require a contracts phase even if backend endpoints ultimately remain unchanged.

## Assumptions

- The user-approved “citizen vertical slice” means landing, login, OTP, and citizen dashboard; it does not include the application wizard.
- Material UI is selected from the proposal's permitted styling alternatives because it is the recommended MVP option.
- Existing backend development OTP and process-local bearer-token behavior are prototype constraints, not an approved production session design; this ticket does not modify or integrate that backend.
- The full frontend proposal remains the broader product direction; the scoped requirements document is authoritative for this ticket.
- English and Telugu content are both delivered for every screen and state in this slice; translation keys remain the only component-facing string source.

## Clarified decisions

| ID | Question | Decision |
|---|---|---|
| Q1 | Should `frontend-01` deliver the entire frontend MVP or a foundation slice? | Foundation slice. |
| Q2 | Which foundation approach should this ticket use? | Citizen vertical slice. |
| Q3 | What does that vertical slice contain? | React/Vite foundation plus landing, mobile login, OTP, citizen dashboard, and cross-cutting quality foundations; the user approved this boundary on 2026-08-09. |
| Q4 | Will the production web session use an HttpOnly cookie/BFF model or a different approved token model, and what CSRF behavior applies? | Use an HttpOnly cookie session. The contracts phase must define cookie attributes, session expiry/logout, unauthorized handling, and the CSRF mechanism; JavaScript must not read or persist the credential. |
| Q5 | Should `frontend-01` include the minimal backend and OpenAPI work required by the frontend slice, or remain frontend-only while backend development proceeds separately? | Frontend-only. Develop against deterministic mocks and generated-client-compatible boundaries; integrate frontend and backend only after both streams are fully developed. |
| Q6 | What should Start new application do until the wizard slice exists: show an explicit unavailable state, be feature-flagged, or target the next ticket's route? | Route to an explicit coming-soon page that is accessible and localization-ready, and replace that boundary when the wizard is delivered. |
| Q7 | Does this slice require complete Telugu copy or translation-ready architecture with English content only? | Deliver complete English and Telugu content for all screens and states in this slice. |

## Open questions

_None remaining._

## Out-of-scope items (explicit)

- Application wizard: separate citizen vertical slices.
- Upload/OCR/document processing: separate document capability.
- Application status, corrections, and certificate screens: later citizen journey slices.
- Registrar/administration portals: later role-specific tickets.
- Legal certificate generation and approval authority: backend-controlled and outside this frontend foundation.
