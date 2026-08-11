# DEV-005 context — Secure authentication and sessions

## Status

Complete on 2026-08-11.

## Delivered

- PostgreSQL-backed OTP challenges with expiry, attempt limits, resend cooldown, source rate
  limiting, single consumption, and concurrent verification protection.
- One durable session model for browser cookies and mobile bearer credentials, with hashed
  credentials, revocation, sliding idle expiry, and a fixed absolute expiry.
- HttpOnly SameSite=Lax web session cookies, separate CSRF cookies, and CSRF validation for
  cookie-authenticated unsafe requests.
- Canonical challenge, verify, session, and logout OpenAPI contracts with stable errors.
- Deprecated Flutter mobile adapters that use the same challenge and session flow rather than
  a parallel authentication implementation.
- Migration handling: process-local prototype tokens are invalidated once at DEV-005 deployment;
  durable sessions created by DEV-005 survive backend-context restart.

## Operator guidance

Use `POST /api/auth/otp-challenges` followed by
`POST /api/auth/otp-challenges/{challengeRef}/verify`. Browser consumers receive session and
CSRF cookies and must echo `X-CSRF-Token` for state changes. Mobile consumers receive one opaque
bearer credential and supply it through the Authorization header. `POST /api/auth/logout` revokes
the current session immediately and is idempotent for callers.

Defaults are a 5-minute challenge lifetime, 5 verification attempts, 30-second resend cooldown,
30-minute sliding idle session lifetime, and 12-hour absolute session lifetime. Raw OTPs, session
credentials, and CSRF values are not persisted or logged.

The development OTP provider is allowed only by explicit local/test configuration. Production
defaults require secure cookies and disable that provider; an approved production provider remains
an open follow-on requirement.

## Boundaries retained

DEV-006 owns React frontend convergence with the generated OpenAPI client and cookie/CSRF browser
integration. Production identity-provider approval, refresh/device management, government
integrations, office-scoped administration, digital signing, and legal issuance remain separate
capabilities.

## Verification

See `test-plan-dev.md` for production-type traceability and the full PostgreSQL 17 verification
evidence.
