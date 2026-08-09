# Contracts: frontend-01 — Frontend Citizen Foundation

status: complete
ticket: frontend-01
contract-scope: frontend-only

## Contract decision

No public/internal OpenAPI, event specification, backend error catalog, or contract changelog is changed by this ticket. Backend work is proceeding independently, and the user explicitly deferred integration until both streams are developed. Creating endpoints, operation IDs, security schemes, or backend error strings here would invent a contract and risk divergence.

This phase instead locks the frontend-facing ports and display models that mock adapters implement now and a generated OpenAPI adapter must implement during convergence.

## Frontend service ports

The following TypeScript-shaped definitions are architectural contracts, not backend wire DTOs:

```ts
type Locale = 'en' | 'te'

type SessionState =
  | { kind: 'anonymous' }
  | { kind: 'citizen'; citizenDisplayName?: string }
  | { kind: 'forbidden-role' }

type OtpChallenge = {
  challengeRef: string
  maskedDestination: string
  resendAvailableAt?: string
}

type CitizenApplicationSummary = {
  applicationId: string
  applicationNumber: string
  applicationType: string
  partyNames?: string
  status: 'draft' | 'submitted' | 'correction-required' | 'approved' | 'completed'
  lastUpdatedAt: string
  nextAction: 'continue' | 'wait' | 'correct' | 'view-certificate'
}

interface AuthenticationService {
  getSession(signal?: AbortSignal): Promise<SessionState>
  requestOtp(command: { mobileNumber: string }, signal?: AbortSignal): Promise<OtpChallenge>
  verifyOtp(command: { challengeRef: string; otp: string }, signal?: AbortSignal): Promise<void>
  logout(signal?: AbortSignal): Promise<void>
}

interface CitizenDashboardService {
  getDashboard(signal?: AbortSignal): Promise<{
    applications: CitizenApplicationSummary[]
  }>
}
```

Rules:

- `challengeRef` is opaque, short-lived navigation state and must not contain a mobile number or credential.
- OTP, cookies, CSRF secrets, access tokens, and refresh tokens are never returned through these ports.
- Dates cross the port as unambiguous ISO-8601 strings and are localized only for display.
- Pages consume display models; a future generated adapter owns wire-to-display mapping.
- All requests are cancellable where the underlying transport supports cancellation.

## Frontend error contract

```ts
type FrontendServiceError = {
  kind:
    | 'validation'
    | 'unauthenticated'
    | 'forbidden'
    | 'rate-limited'
    | 'network'
    | 'timeout'
    | 'server'
    | 'unknown'
  fieldErrors?: Record<string, string>
  retryAfterSeconds?: number
  correlationId?: string
}
```

- `kind` values are frontend normalization categories, not claimed backend error-code strings.
- A transport adapter allow-lists safe `correlationId` characters/length before display.
- Unknown backend codes map to `unknown`; raw response bodies never reach UI, logs, or telemetry.
- Localization maps categories and safe field-validation keys to English/Telugu messages.
- The integration ticket must add an explicit backend-code-to-category map using the authoritative backend error catalog.

## Mock scenario contract

Deterministic typed mock-service scenarios cover:

| Scenario | Required behavior |
|---|---|
| `anonymous` | Session query returns anonymous; protected route replaces navigation with login. |
| `otp-requested` | Valid login returns a challenge and masked destination. |
| `otp-invalid` | Verification returns a localized field/action error without logging OTP. |
| `citizen-session` | Verification establishes opaque mock session semantics; session refetch returns citizen. |
| `session-expired` | Session/dashboard returns unauthenticated and clears protected query state. |
| `dashboard-empty` | Authenticated citizen receives an empty application list. |
| `dashboard-populated` | Summaries contain only the approved display fields. |
| `dashboard-action-required` | Correction-required item is prioritized with textual next action. |
| `network-failure` | Request fails recoverably with explicit retry where safe. |
| `delayed` | Pending/loading UI remains accessible and duplicate mutations remain disabled. |

Mock services implement the frontend ports but are not exported as backend schemas.

## Future HttpOnly-cookie adapter expectations

The convergence ticket must validate these expectations against backend OpenAPI and security behavior:

- Credentialed same-origin or approved cross-origin requests use an HttpOnly, Secure cookie with an explicit SameSite policy.
- JavaScript never reads the session credential.
- State-changing requests follow the backend's authoritative CSRF mechanism.
- Session expiry, logout, unauthorized responses, and role mismatch map to the frontend session/error contract.
- Login and OTP mutations are not automatically retried.
- The generated client is wrapped once in `src/api/`; features do not import transport DTOs directly.

## Reused and skipped artefacts

| Artefact | Action | Reason |
|---|---|---|
| `docs/contracts/apis/public/API_Spec.yaml` | Not created | No authoritative backend surface exists in this frontend-only ticket. |
| Internal OpenAPI | Not created | No internal endpoint is in scope. |
| Event spec | Not created | The slice owns no event producer/consumer. |
| Backend error catalog | Not changed | No backend error codes are authored or reused. |
| Contract changelogs | Not changed | No externally shareable backend contract changed. |

## Traceability

| Requirement | Contract coverage |
|---|---|
| FE-FND-04–06 | Authentication port, session state, normalized errors, and mock scenarios. |
| FE-FND-07–09 | Dashboard port/display model and dashboard/coming-soon boundary. |
| FE-FND-11 | Locale union and localized error/message mapping requirement. |
| FE-FND-12 | Generated-adapter boundary and explicit no-invented-wire-contract rule. |
| FE-FND-13 | Opaque cookie expectations and sensitive-value exclusions. |
| FE-FND-14–15 | Deterministic scenario matrix consumable by all test layers. |

## Open questions

None for frontend implementation. Backend code strings, paths, schemas, CSRF mechanics, and cookie attributes are intentionally deferred to convergence.

