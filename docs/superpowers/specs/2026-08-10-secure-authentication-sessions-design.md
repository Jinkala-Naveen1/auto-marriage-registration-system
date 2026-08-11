# DEV-005 Secure Authentication and Sessions Design

## Goal

Replace process-local bearer authentication with durable, revocable PostgreSQL-backed
sessions while supporting both the browser frontend and the Flutter mobile client. Browser
credentials remain inaccessible to JavaScript; mobile credentials remain opaque and
short-lived. Both transports resolve to the same authenticated-principal boundary.

## Scope

DEV-005 includes:

- Durable OTP challenges with expiry, resend cooldown, bounded verification attempts, and
  PostgreSQL-backed rate limiting.
- A replaceable `OtpProvider` boundary with the development OTP retained only as a local
  adapter.
- Durable sessions with idle expiry, absolute expiry, revocation, last-used tracking, and
  credential rotation-ready storage.
- HttpOnly cookie authentication and CSRF protection for browser clients.
- Opaque bearer authentication for the Flutter mobile client.
- Authentication, session, logout, restart, concurrency, security, and OpenAPI tests.
- Stable public authentication errors without credential disclosure.

DEV-005 excludes the final government OTP provider, frontend HTTP adapter integration, MFA,
biometrics, password authentication, office-scoped registrar administration, and production
notification delivery.

## Architecture

### Shared authentication domain

`AuthenticationService` coordinates challenge issuance, OTP verification, session creation,
session resolution, and logout. It depends on `OtpProvider`, `OtpChallengeRepository`,
`SessionRepository`, `UserRepository`, `Clock`, a cryptographically secure token generator,
and hashing utilities. Controllers never read repositories or compare credentials directly.

`AuthenticatedPrincipal` contains the user ID, mobile number, role, session ID, and client
type. Application services receive this principal or the existing domain user projection;
they do not depend on cookies, bearer headers, OTP values, or transport details.

### OTP provider boundary

`OtpProvider` accepts a normalized mobile number and challenge reference. The local adapter
uses development OTP `123456`, but the domain stores only a keyed hash scoped to the
challenge. Replacing the adapter with a government-approved provider must not change session
or application behavior.

### Dual transport sessions

One `auth_sessions` table supports both transports:

- `WEB` sessions return an opaque session cookie plus a separate CSRF value.
- `MOBILE` sessions return an opaque bearer token once in the verification response.
- Only SHA-256 credential hashes and CSRF hashes are stored.
- An Authorization header and session cookie supplied together must resolve to the same
  session; conflicting credentials are rejected.
- Authorization headers take no silent precedence over cookies.

The raw session credential has sufficient entropy from `SecureRandom`. Authentication uses
constant-time hash comparison after indexed lookup by the credential hash.

## API Contract

### Create OTP challenge

`POST /api/auth/otp-challenges`

Request:

```json
{
  "mobileNumber": "9876543210",
  "clientType": "WEB"
}
```

Response includes an opaque `challengeRef`, masked destination, and expiry timestamp. Local
development may expose a clearly labeled development hint only under an explicit local/test
profile; production profiles never expose an OTP.

### Verify OTP

`POST /api/auth/otp-challenges/{challengeRef}/verify`

Request contains the OTP. Verification atomically consumes the challenge and creates at most
one session.

- `WEB`: response sets the session cookie and CSRF cookie; the body contains the
  privacy-safe session summary but no session credential.
- `MOBILE`: response body contains the bearer token once plus the privacy-safe session
  summary.

### Read session

`GET /api/auth/session` resolves cookie or bearer authentication and returns user ID, role,
client type, and safe display data. It never returns token hashes, raw credentials, OTP data,
or internal expiry bookkeeping.

### Logout

`POST /api/auth/logout` revokes the current session. Web logout requires CSRF validation and
clears both cookies. Logout is idempotent from the client's perspective.

Existing protected endpoints migrate from the process-local token map to the shared
credential resolver. During DEV-005, `/api/auth/request-otp` and `/api/auth/verify-otp`
remain deprecated `MOBILE` compatibility adapters over the same challenge and session
services because the current Flutter prototype consumes them. `/api/me` remains a deprecated
alias of `GET /api/auth/session`. The canonical OpenAPI contract marks these paths deprecated
and directs new consumers to the endpoints above; removal requires a later migration ticket.

## Persistence

### `otp_challenges`

- UUID challenge ID.
- Normalized mobile number and client type.
- OTP hash and provider reference.
- Created, expires, last-sent, verified, revoked, and locked timestamps as applicable.
- Failed-attempt count and state.
- Optimistic version for concurrent verification.

### `auth_sessions`

- UUID session ID and user ID.
- Client type and credential hash.
- Optional CSRF hash for web sessions.
- Created, last-used, idle-expiry, absolute-expiry, and revoked timestamps.
- Optional replacement-session reference for future rotation without implementing refresh
  tokens in this ticket.

Indexes support credential lookup, mobile/challenge rate checks, user revocation, and expired
record cleanup. Correct authentication never depends on cleanup having executed.

## Time and Policy Defaults

- OTP challenge lifetime: 5 minutes.
- Maximum verification attempts: 5.
- Resend cooldown: 30 seconds.
- Session idle lifetime: 30 minutes.
- Session absolute lifetime: 12 hours.
- Successful authenticated activity extends idle expiry without exceeding absolute expiry.
- Web session cookie: HttpOnly, SameSite=Lax, path `/`, and Secure outside explicit local/test
  profiles.
- CSRF cookie: SameSite=Lax, path `/`, readable by the browser, and echoed through
  `X-CSRF-Token` on state-changing requests.

Policy values are configuration properties with validated safe defaults. Tests use a fixed
clock rather than sleeping.

## Rate Limiting and Concurrency

PostgreSQL is the initial multi-instance authority for challenge issue and verification
limits. Limits apply per normalized mobile number and a privacy-preserving request-source
key where available. Responses do not reveal whether a mobile number already belongs to a
user.

Concurrent verification uses optimistic compare-and-set or row locking so one challenge can
create at most one session. Logout and expiry checks are safe under concurrent requests.
Session `last_used_at` updates may be throttled to avoid a database write on every request,
but authorization always evaluates current revocation and expiry state.

## Error Contract

Stable errors include:

- `INVALID_AUTH_REQUEST`
- `OTP_CHALLENGE_NOT_FOUND`
- `OTP_CHALLENGE_EXPIRED`
- `OTP_ATTEMPTS_EXCEEDED`
- `INVALID_OTP`
- `AUTH_RATE_LIMITED`
- `AUTHENTICATION_REQUIRED`
- `SESSION_EXPIRED`
- `SESSION_REVOKED`
- `CONFLICTING_AUTH_CREDENTIALS`
- `CSRF_VALIDATION_FAILED`

Errors contain no raw OTP, cookie, bearer token, hashes, mobile-number existence signal,
stack trace, or infrastructure detail.

## Security Boundaries

- Raw OTPs, session credentials, and CSRF values are never persisted or logged.
- Credential generation uses `SecureRandom`; comparison uses constant-time operations.
- Browser session credentials never appear in response JSON, URLs, browser storage,
  analytics, or frontend-visible logs.
- Bearer credentials are accepted only through the Authorization header.
- CSRF validation applies to cookie-authenticated unsafe methods; bearer-only mobile requests
  are not subject to browser CSRF because browsers do not attach the custom header
  automatically.
- Role, ownership, and lifecycle authorization remain enforced by backend domain services.
- Production configuration rejects insecure cookie settings and the development OTP adapter.

## Testing

Test-first implementation covers:

- Challenge creation, normalization, masking, expiry, cooldown, rate limiting, attempt
  exhaustion, successful consumption, and replay prevention.
- Concurrent verification producing exactly one session.
- Web cookie attributes, credential absence from JSON, session resolution, CSRF success and
  failure, logout, and cookie clearing.
- Mobile bearer issuance, resolution, expiry, logout, and revocation.
- Conflicting cookie and bearer credentials.
- Idle sliding within the absolute lifetime and deterministic boundary expiry.
- Session persistence across Spring context restart and use from multiple contexts.
- PostgreSQL containing hashes rather than issued raw values.
- Existing citizen ownership, registrar authorization, submission, and application API
  regressions.
- OpenAPI request, response, cookie/header, and stable-error schemas.

## Delivery and Migration

The migration adds authentication tables without altering existing user or application IDs.
Process-local tokens become invalid when DEV-005 is deployed; clients must authenticate again.
This one-time prototype logout is explicit and acceptable because the existing tokens are not
durable and no production session contract exists.

The Flutter client may continue using Authorization headers with the new mobile credential.
The React frontend remains on mocks until DEV-006 adopts the cookie/CSRF contract and generated
OpenAPI adapter.

## Follow-on Work

- DEV-006 integrates the React frontend and generated OpenAPI client.
- A government-approved OTP/identity provider replaces the development adapter.
- Office-scoped official authentication and administration remain separate capabilities.
- Advanced device management, refresh-token families, MFA, and biometric authentication
  require later approved requirements.
