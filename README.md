# Auto Marriage Registration System

End-to-end prototype for citizen marriage-registration applications and registrar review, with Java/Spring backend, Flutter mobile client, and a frontend-only React citizen web foundation.

## Included

- Development OTP login with OTP `123456`
- Typed, versioned citizen draft creation, incremental save/resume, submission, corrections, and status tracking
- Registrar queue, correction requests, rejection, and approval
- Draft certificate number and public verification code
- Java 21 Spring Boot API
- Flutter Android-first mobile source
- PostgreSQL and backend Docker environment
- Automated backend integration tests and PowerShell smoke test
- React/TypeScript/Vite citizen web foundation with English/Telugu, mock authentication, protected dashboard, accessibility checks, and Playwright coverage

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

Removing the named volume is irreversible for this local environment.

## Run backend tests

The project can use the Maven installation bundled with IntelliJ, or a normal Maven 3.9+ installation:

```powershell
mvn -f backend/pom.xml test
```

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

The web slice currently uses deterministic frontend mocks; it does not call the backend yet.

```powershell
cd frontend
npm install
npm run dev
npm run verify
```

See `frontend/README.md` for routes, localization, security boundaries, tests, and the deferred integration contract.

## Repository layout

- `backend/` — Spring Boot API and integration tests
- `mobile-app/` — Flutter app and widget tests
- `frontend/` — React citizen web foundation and automated browser tests
- `scripts/` — end-to-end smoke test
- `docs/superpowers/` — design and implementation plan

## Prototype storage note

PostgreSQL is authoritative for prototype users, marriage applications, lifecycle
history, and draft certificates. Bearer tokens remain process-local, so restarting
the backend invalidates active sessions even though the persisted domain records
remain available after a new login.
