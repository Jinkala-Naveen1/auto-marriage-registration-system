# Frontend Citizen Foundation — High-Level Design

## 1. Purpose

### Objective

Provide the capability-owned architecture for the responsive citizen web application and its first journey: landing, mobile login, OTP verification, authenticated dashboard, and the new-application coming-soon boundary.

### Scope

This flow-forward baseline covers the browser application only. It uses deterministic mocks until a separately developed backend and OpenAPI contract are ready for integration. Application forms, documents/OCR, registrar workflows, corrections, submission, status, and certificates are outside this slice.

## 2. Solution Summary

- React + TypeScript + Vite application organized by feature.
- Material UI theme and accessible shared compositions; no bespoke component system.
- React Router route tree with public, authentication, citizen-protected, and fallback boundaries.
- TanStack Query for session and dashboard server-state simulations.
- React Hook Form and Zod for mobile-number and OTP input behavior.
- Feature service ports backed by deterministic in-process mock scenarios now and generated OpenAPI adapters later.
- HttpOnly cookie session semantics: the browser credential is opaque to JavaScript and session state is queried.
- English and Telugu translation resources for every delivered screen and state.
- Layered Vitest/RTL, accessibility, Playwright, and visual-regression verification.

## 3. Solution Overview

### Architecture

```mermaid
flowchart LR
    Browser[Browser]
    Router[React Router]
    Pages[Feature pages]
    UI[Material UI compositions]
    Query[TanStack Query hooks]
    Ports[Typed frontend service ports]
    Mock[Deterministic mock-service scenarios]
    Adapter[Future generated OpenAPI adapter]
    Backend[Separately developed backend]
    I18n[English and Telugu resources]

    Browser --> Router --> Pages
    Pages --> UI
    Pages --> Query --> Ports
    Ports --> Mock
    Ports -. integration ticket .-> Adapter --> Backend
    Pages --> I18n
```

The application shell owns providers, top-level responsive layout, language selection, route-level error handling, and focus restoration. Features own pages, schemas, query hooks, mapping to display models, and feature-specific components. Shared components remain domain-neutral.

## 4. Synchronization / Processing

### Processing Flow

1. The public route renders immediately in the selected language.
2. Login validates a mobile number locally, submits once, and navigates to OTP verification only after a successful mock service result.
3. OTP verification submits once; success invalidates the session query and navigates to the citizen dashboard.
4. The protected route queries session status. Loading has a named accessible state; unauthenticated/expired results replace navigation with login; citizen sessions render the dashboard.
5. Dashboard data is queried separately and rendered as populated, empty, action-required, or recoverable-error content.
6. Start new application navigates to an explicit coming-soon route.

### Sequence Diagram

```mermaid
sequenceDiagram
    actor Citizen
    participant UI as React UI
    participant Query as Query/Form layer
    participant Port as Frontend service port
    participant Mock as Mock service

    Citizen->>UI: Enter mobile number
    UI->>Query: Submit validated login form
    Query->>Port: requestOtp(mobile)
    Port->>Mock: credentialed request
    Mock-->>Port: accepted or safe error
    Port-->>Query: result
    Query-->>UI: Navigate to OTP or show error
    Citizen->>UI: Enter OTP
    UI->>Query: Submit once
    Query->>Port: verifyOtp(challenge, otp)
    Port->>Mock: credentialed request
    Mock-->>Port: opaque session established
    Query->>Query: Invalidate session
    Query-->>UI: Navigate to dashboard
```

### Synchronous Processing

All slice operations are request/response interactions. Forms prevent duplicate pending submissions. Query cancellation prevents stale page updates after navigation. Display models remove backend-shaped details from page components.

### Asynchronous Processing

No background business process is owned by this frontend slice. Query refetch is limited to explicit navigation, focus/reconnect policies approved per query, and user-triggered retry. Legal or destructive actions are absent.

### Failure Handling

- Validation errors appear inline and are announced.
- Known service errors map to localized, actionable messages.
- Unknown errors show a localized retry message and a safe correlation reference when available.
- Unauthorized/session-expired results clear query state and replace navigation with login.
- Network loss is shown explicitly; only safe reads may retry automatically.
- Route/render failures use a localized error boundary rather than a blank screen.

### Retry Model

Dashboard reads may use bounded query retry for transient failures. Login and OTP mutations never retry automatically; the citizen explicitly retries. No action can create duplicate legal requests in this slice.

## 5. Downstream / Integrations

- Current development uses typed deterministic mock services only.
- A later convergence ticket supplies the generated OpenAPI adapter, final cookie/CSRF details, endpoint error mappings, and backend integration tests.
- The service-port boundary prevents mock shapes from becoming an accidental backend contract.

## 6. References

| Artefact | Path |
|---|---|
| LLD | `docs/design/frontend-citizen-foundation-lld.md` |
| Database design | None — browser owns no durable domain store |
| OpenAPI | Deferred to backend/frontend convergence; canonical future location `docs/contracts/apis/public/API_Spec.yaml` |
| Event spec | None |
| Error catalog | Frontend mapping contract produced in `/sdlc.contracts`; backend codes deferred to convergence |
| Build profile | Vite/npm scripts defined during implementation |
| Ticket delta | `specs/frontend-01-frontend/design.md` |

## 7. Open questions

None.
