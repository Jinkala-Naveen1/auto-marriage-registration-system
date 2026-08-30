# Auto Marriage Registration System

End-to-end prototype for citizen marriage-registration applications and registrar review, with Java/Spring backend, Flutter mobile client, and an integrated React citizen web foundation.

## Included

- Durable OTP challenge authentication for browser and mobile clients; the OTP `123456` is available only in the explicit local development configuration
- Typed, versioned citizen draft creation, incremental save/resume, submission, corrections, and status tracking
- Registrar queue, correction requests, rejection, and approval
- Durable metadata-only evidence checklist, citizen declarations, registrar evidence review, and correction/resubmission gates
- Draft certificate number and public verification code
- Java 21 Spring Boot API
- Flutter Android-first mobile source
- PostgreSQL and backend Docker environment
- Automated backend integration tests and PowerShell smoke test
- React/TypeScript/Vite citizen web foundation with English/Telugu, backend authentication, protected dashboard, accessibility checks, and live Playwright coverage

This prototype does **not** issue a legally valid marriage certificate. Aadhaar eKYC, digital signatures, payments, production SMS, biometrics, AI decisions, and government integrations require separate approvals and implementation.

## Accounts

- Registrar: `9000000000`
- Citizen: any other 10-digit number
- Development OTP: `123456`

## Run backend

PostgreSQL must be available before the backend starts. The Compose configuration
starts PostgreSQL for local development; when running the backend outside Compose,
provide a reachable PostgreSQL datasource through `DB_URL`, `DB_USER`, and
`DB_PASSWORD`.

Flyway runs during backend startup and applies the schema migrations before the
application serves requests.

```powershell
docker compose up --build -d
docker compose ps
powershell -File scripts/smoke-test.ps1
```

Stop services:

```powershell
docker compose down
```

Compose stores the local database in its named `postgres-data` volume, so normal
container restarts preserve prototype users, applications, history, and draft
certificates. To deliberately discard that local data, remove the Compose volumes:

```powershell
docker compose down -v
```

### Local OCR demo

The backend accepts English PNG, JPEG, and PDF documents for bride, groom, witness, and wedding-card extraction. Compose installs Tesseract with the English language pack and stores uploaded files in the persistent `ocr-documents` volume at `/var/lib/automarriage/documents`.

OCR output is advisory, not identity verification. The citizen must review and explicitly confirm selected values with the current quoted application version in `If-Match`; extraction alone never changes the application draft. Synthetic, visibly invalid test documents are under `docs/test/fixtures/ocr`.

Start and verify the demo runtime with:

```powershell
docker compose up --build -d
docker compose ps
docker compose exec backend tesseract --version
```

Local defaults limit uploads and PDF page count through the `app.ocr` configuration. Uploaded files remain local when `docker compose down` is used and are removed with the named volume only when `docker compose down -v` is explicitly run.

Removing the named volume is irreversible for this local environment.

## Run backend tests

The project can use the Maven installation bundled with IntelliJ, or a normal Maven 3.9+ installation:

```powershell
mvn -f backend/pom.xml test
```

## Authentication (DEV-005)

The canonical authentication API is:

- `POST /api/auth/otp-challenges` creates a `WEB` or `MOBILE` OTP challenge.
- `POST /api/auth/otp-challenges/{challengeRef}/verify` verifies the challenge and creates a session.
- `GET /api/auth/session` resolves the current session.
- `POST /api/auth/logout` revokes the current session.

Web verification sets an HttpOnly, SameSite=Lax `AMRS_SESSION` cookie plus a separate
SameSite=Lax `AMRS_CSRF` cookie. Browser requests that change state must echo the CSRF
value in the `X-CSRF-Token` header. Mobile verification returns one opaque bearer credential
in the response; supply it only in `Authorization: Bearer <credential>`.

OTP challenges expire after 5 minutes, allow 5 verification attempts, and apply a 30-second
resend cooldown. Sessions have a 30-minute sliding idle lifetime and a 12-hour absolute
lifetime. Logout is idempotent and revocation takes effect immediately.

The Compose configuration is explicitly local development: it enables the development OTP
provider and insecure cookies only under the explicit `local` Spring profile. It also supplies
fixed, clearly non-production OTP and request-source peppers solely to make the documented local
stack runnable. Do not reuse, override, or deploy those Compose values outside local development:
production deployments must provide unique secret `OTP_HASH_PEPPER` and `REQUEST_SOURCE_PEPPER`
values, retain secure cookies, and disable the development OTP provider. Startup rejects insecure
cookies or the development OTP provider unless the explicit `local` or `test` profile is active.
DEV-005 replaces process-local prototype tokens
with PostgreSQL-backed sessions, so deployment invalidates any legacy prototype token and
clients must authenticate again. The deprecated `/api/auth/request-otp`, `/api/auth/verify-otp`,
and `/api/me` paths remain mobile compatibility adapters; new consumers must use the canonical
paths above.

## Citizen draft API

- `POST /api/applications` creates a typed version-1 draft.
- `GET /api/applications/{id}` resumes the complete owned draft.
- `PUT /api/applications/{id}` replaces the editable draft and requires a quoted `If-Match` version.
- `POST /api/applications/{id}/submit` requires the current quoted `If-Match` version and an
  `Idempotency-Key` containing 8–128 ASCII letters, digits, `.`, `_`, `:`, or `-`.
- `GET /api/applications/mine` returns privacy-safe summaries rather than identity or full address data.
- `GET /v3/api-docs` publishes the executable OpenAPI contract.

Drafts may be incomplete, but every supplied value is validated. Unknown JSON fields and server-owned fields are rejected. PostgreSQL JSONB remains authoritative, and recognized prototype payload values are mapped without silently discarding unmapped legacy data.

Submission requires bride and groom names and birth dates, marriage date, venue and place,
at least two named witnesses, and both parties to be at least 18 on the marriage date. A
successful retry with the same application, version, actor, and idempotency key returns the
original response without creating another lifecycle transition. Reusing that key for a
different request returns `IDEMPOTENCY_KEY_REUSED`.

## Evidence workflow (DEV-007)

Citizens provide metadata for exactly six items: bride/groom identity, bride/groom age proof,
address proof, and marriage evidence. `PUT /api/applications/{id}/evidence/{type}` accepts only
an original filename and optimistic `expectedVersion`; the backend generates the opaque reference.
Citizens then accept both required declarations through `PUT /api/applications/{id}/declarations`.
Submission is blocked until all six rows and both declarations exist.

Registrars review each item through
`POST /api/registrar/applications/{id}/evidence/{type}/review`. Requesting correction requires a
review note and invalidates both declarations. The citizen replaces the affected metadata,
reconfirms both declarations, and resubmits. Approval is blocked until all six current evidence
items are accepted; approval creates one draft certificate that the citizen can retrieve and the
public can verify by code.

This is workflow simulation only. No binary file, filesystem path, URL, OCR result, legal identity
verification, digital signature, or legally valid certificate is accepted, stored, or produced.

## Run mobile app

If Android scaffolding is not present, generate it once:

```powershell
cd mobile-app
flutter create --platforms=android --org com.automarriage .
flutter pub get
flutter test
flutter run --dart-define=API_URL=http://10.0.2.2:8080/api
```

For a physical device, replace `10.0.2.2` with the development computer's LAN IP.

## Run citizen web frontend

Start the Compose backend first, then run Vite. Vite proxies `/api` and `/v3/api-docs` to
`http://127.0.0.1:8080` by default.

```powershell
docker compose up --build -d
cd frontend
npm install
npm run dev
npm run verify
npm run e2e:integration
```

Use `npm run api:generate` after exporting the running backend contract with
`powershell -File scripts/export-openapi.ps1`. `npm run verify:integration` is the complete
API-drift, compile, unit, build, deterministic-browser, and live-browser gate and assumes the
Compose services are already healthy. Stop the stack with `docker compose down`; this preserves
the named database volume.

The fixed OTP `123456` is available only in the explicit local/test profile. The citizen
application wizard remains a deliberate coming-soon boundary.

See `frontend/README.md` for routes, localization, security boundaries, and test commands.

## Repository layout

- `backend/` — Spring Boot API and integration tests
- `mobile-app/` — Flutter app and widget tests
- `frontend/` — React citizen web foundation and automated browser tests
- `scripts/` — end-to-end smoke test
- `docs/superpowers/` — design and implementation plan

## Prototype storage note

PostgreSQL is authoritative for prototype users, marriage applications, lifecycle history,
evidence metadata, declarations, draft certificates, OTP challenges, and session hashes. Raw OTPs, session credentials, and
CSRF values are never stored. Restarting a backend instance does not invalidate an active
durable DEV-005 session; only pre-DEV-005 process-local prototype tokens require re-login.
