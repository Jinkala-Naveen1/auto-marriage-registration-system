# Task 3 Report — Citizen Evidence Service and API

## Delivered

- Added `EvidenceService` with citizen-role and ownership checks that return the same 404 response for another citizen's existing application and a missing application.
- Added GET/PUT evidence endpoints using the existing authentication resolver, so bearer requests work and cookie-authenticated mutations remain protected by the existing CSRF interceptor.
- Added metadata-only request/response models. Request JSON accepts only `originalFilename` and `expectedVersion`; Jackson rejects reference, URL, and file-content fields.
- Generates evidence references inside the backend with 32 random bytes, base64url encoded without padding (43 characters).
- Delegates mutation to the established `EvidenceRepository`, preserving its parent-row state lock, optimistic evidence version, and centralized filename policy.
- Added stable evidence error mapping: metadata validation `400`; stale evidence version and state conflicts `409`.

## TDD evidence

1. Initial focused test command failed at test compilation because `EvidenceService` and `ProvideEvidenceRequest` did not yet exist.
2. The minimal implementation then made the focused suite green.

## Verification

- Passed: `./backend/mvnw.cmd -f backend/pom.xml '-Dtest=EvidenceServiceTest,EvidenceApiTest' test`
  - 9 tests, 0 failures, 0 errors.
- `git diff --check` passed.
- The full backend suite was attempted once but was interrupted before any application assertions by an external Windows lock on `backend/target/test-classes/com/automarriage/evidence/EvidenceServiceTest.class`. A later rerun of the focused suite also briefly encountered unavailable Docker access; Docker subsequently recovered and the focused suite passed fresh.

## Scope hygiene

- No `.idea` changes were staged or committed; those pre-existing workspace changes remain untouched.
