# DEV-005 Final Fixes Report

Date: 2026-08-11

## Delivered

- Local Docker Compose now supplies explicit, clearly non-production OTP and request-source
  peppers and activates the `local` Spring profile. The README states that these values are
  local-only and that deployment must supply unique secret peppers.
- Startup policy rejects `secure-cookies=false` or `development-otp-enabled=true` unless the
  environment explicitly activates the `local` or `test` profile. Test resources activate `test`.
- Authentication duration properties reject zero and negative values; idle session lifetime may
  not exceed absolute session lifetime.
- CSRF does not inspect cookie credentials for public OTP issue/verify endpoints, allowing a
  browser with an expired or revoked cookie to re-authenticate. A stale expired/revoked browser
  logout remains idempotent and clears both cookies without CSRF; bearer logout remains cookie-free.
- Protected application and registrar OpenAPI operations declare bearer-or-cookie security,
  document `X-CSRF-Token` for unsafe mutations, and expose typed 401/403 auth and CSRF errors.

## Test-Driven Evidence

- RED: the added runtime-policy test initially failed at test compilation because
  `AuthRuntimePolicy` did not exist.
- GREEN focused suite:
  `./backend/mvnw.cmd -f backend/pom.xml '-Dtest=AuthRuntimePolicyTest,AuthPropertiesTest,CsrfApiTest,WebAuthenticationApiTest,ApplicationOpenApiTest' test`
  completed with 25 tests, 0 failures, 0 errors.
- Full suite:
  `./backend/mvnw.cmd -f backend/pom.xml test`
  completed with 148 tests, 0 failures, 0 errors.
- `docker compose config --quiet` completed successfully; resolved configuration includes
  `SPRING_PROFILES_ACTIVE=local`, `OTP_HASH_PEPPER`, and `REQUEST_SOURCE_PEPPER`.

The first non-escalated full-suite attempt could not open Docker's Windows named pipe for
Testcontainers. Re-running the same suite with Docker access allowed passed as recorded above.

## Scope

Only authentication policy/HTTP behavior, OpenAPI metadata and tests, local Compose/README
documentation, and this report are included. User-owned `.idea` changes remain unmodified and
unstaged.
