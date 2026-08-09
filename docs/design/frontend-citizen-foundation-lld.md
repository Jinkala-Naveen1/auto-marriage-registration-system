# Frontend Citizen Foundation — Low-Level Design

## 1. Purpose

### Objective

Define implementable component, state, route, failure, accessibility, security, localization, and test boundaries for the citizen foundation slice without inventing backend contracts.

## 2. References

| Artefact | Path |
|---|---|
| HLD | `docs/design/frontend-citizen-foundation-hld.md` |
| Database design | None — no browser domain persistence |
| OpenAPI | Deferred to convergence; future canonical path `docs/contracts/apis/public/API_Spec.yaml` |
| Event spec | None |
| Error catalog | Ticket frontend error mapping produced by `/sdlc.contracts` |
| Spec | `specs/frontend-01-frontend/spec.md` |

## 3. Service Design

### Internal components

```mermaid
flowchart TD
    App[app bootstrap]
    Providers[providers]
    RouteTree[router]
    Public[public feature]
    Auth[authentication feature]
    Dashboard[dashboard feature]
    Components[shared components]
    Services[service ports]
    Mocks[test and dev mocks]
    Locale[i18n resources]

    App --> Providers --> RouteTree
    RouteTree --> Public
    RouteTree --> Auth
    RouteTree --> Dashboard
    Public --> Components
    Auth --> Components
    Dashboard --> Components
    Auth --> Services --> Mocks
    Dashboard --> Services
    Providers --> Locale
```

Target ownership:

- `src/app/`: bootstrap, provider composition, router, configuration, query defaults, global error boundary.
- `src/features/public/`: landing and coming-soon pages.
- `src/features/authentication/`: login/OTP schemas, pages, mutations, session query, protected-route boundary.
- `src/features/dashboard/`: dashboard query, display-model mapping, application summaries and states.
- `src/components/`: domain-neutral layout, feedback, navigation, and form compositions.
- `src/api/`: HTTP transport, frontend service ports, future generated adapter boundary, safe error normalization.
- `src/i18n/`: English/Telugu resources, initialization, language selection.
- `src/test/` and `src/api/mockServices.ts`: render helpers, deterministic fixtures/scenarios, and accessibility utilities.

No file owns both transport DTO adaptation and visual rendering. No component reads an authentication credential.

## 4. Synchronous Processing

### Create / Update

#### Login

- Zod accepts a normalized configured mobile format and returns localized validation keys.
- React Hook Form owns input/touched/submitting state.
- `requestOtp` receives a frontend command containing only the normalized mobile number.
- Pending state disables repeat submission and announces progress.
- Success stores only non-sensitive, short-lived challenge navigation state; the mobile number is masked when redisplayed.
- Refreshing OTP without safe challenge context returns to login with an explanation.

#### OTP verification

- OTP input supports paste, keyboard editing, error announcement, and a single semantic field even if visually segmented.
- `verifyOtp` never writes the OTP to URL, storage, console, analytics, or error telemetry.
- Success invalidates session status and replaces browser history with the dashboard route.
- Failure leaves recoverable input focus at the field/error summary.

#### Language

- Language selection supports English and Telugu on every route.
- The non-sensitive locale preference may persist in localStorage; authentication and identity values may not.
- English is the fallback only for technical missing-key recovery; verification fails if a delivered Telugu key is absent.

### Retrieve

#### Protected session

- `useSession` returns `loading | authenticated-citizen | unauthenticated | error`.
- A future adapter sends credentialed requests backed by an HttpOnly cookie.
- `authenticated-citizen` renders nested routes; other roles render a safe access-denied boundary.
- `unauthenticated` replaces navigation with `/login` and a non-sensitive return path allow-listed by the router.

#### Dashboard

- `useCitizenDashboard` returns a frontend display model, not transport DTOs.
- State precedence is route/render error, initial loading, request error, empty, then populated.
- Action-required applications appear before passive items and include text/icon semantics in addition to color.
- Each summary contains only application number, type, appropriate party names, mapped citizen status, last updated, and next action.

## 5. Asynchronous Processing

### Downstream provisioning

None. The typed mock service supplies deterministic scenario selection only.

### External identifier processing

Application identifiers are opaque display/navigation values. The frontend does not derive legal meaning or expose sensitive identifiers in telemetry.

## 6. State Management

### Business lifecycle

This slice does not own the application lifecycle. Mock fixtures exercise dashboard display categories only: draft, submitted, correction required, approved, and completed.

### Provisioning lifecycle

None.

### Runtime-derived statuses

- Query state derives loading/error/success and is not persisted.
- Authentication derives from session status, never the presence of a JavaScript token.
- Action-required presentation derives from the mapped dashboard item's next action.
- Network status may enhance failure messaging but never declares a request successful.

## 7. Failure Handling

### Retry Strategy

- Safe dashboard reads: bounded automatic retry for transient failures, followed by an explicit Retry control.
- Login/OTP mutations: no automatic retry; explicit resubmission only.
- Unauthorized: clear/invalidate sensitive query cache and replace-route to login.
- Unknown service error: localized generic message plus sanitized correlation ID when present.
- Component/render error: route-level localized recovery page.
- Missing translation: development/test failure; production English fallback with technical telemetry containing only the key.

## 8. Audit & observability

- Frontend technical events use an allow-list such as `screen_render_error`, `api_timeout`, and `mock_scenario_started` in development.
- Event payloads exclude mobile number, OTP, cookie/token, names, application contents, and document data.
- Browser console receives no sensitive values.
- No local audit database or durable browser domain state is introduced.

## 9. Design Decisions

- Material UI theme tokens define typography, spacing, breakpoints, focus, and semantic states.
- Breakpoints verify citizen behavior at 320px+, 768px+, and 1024px+ without separate mobile markup.
- Route changes move focus to the page heading; errors use live regions and focus summaries appropriately.
- Service ports isolate views from future generated OpenAPI types.
- Mock-service scenarios cover anonymous/citizen session, invalid OTP, empty dashboard, populated dashboard, and action-required dashboard; component tests cover delay and failure presentation.
- Playwright documents and compares critical English/Telugu screen states at desktop and 320px widths.

## 10. Future Extensibility

- Replace the mock service implementation with the generated OpenAPI adapter without changing page contracts.
- Add CSRF header/token behavior inside the transport adapter after the backend contract is authoritative.
- Replace coming-soon with nested application-wizard routes.
- Extend translation namespaces and shared primitives rather than duplicating portal-specific foundations.
- Lazy-load future registrar, admin, document-preview, and wizard route groups.
