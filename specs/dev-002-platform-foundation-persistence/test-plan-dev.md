# Developer test plan — dev-002 Platform Foundation and PostgreSQL Persistence

**Track:** `--tests=dev`
**Home:** `specs/dev-002-platform-foundation-persistence/test-plan-dev.md` + `backend/src/test/`
**Primary axis:** production type under `backend/src/main` → tests under `backend/src/test`

## Scope / FA

This completed Dev-track map covers the `dev-002` PostgreSQL persistence slice:
Flyway-backed durable prototype domain state (AC-16.1), optimistic application
updates (AC-2.3), PostgreSQL integration testing (AC-18.2), and synchronized
evidence (AC-18.4). The supplied central suite result is 27 tests, zero failures,
and zero errors.

## Production types under test

| Production type (`src/main`) | Responsibility slice | Notes |
|---|---|---|
| `persistence.JdbcUserRepository` | Persistent citizen and registrar identity lookup/creation | Bearer tokens remain outside this adapter. |
| `persistence.JdbcApplicationRepository` | Application payload, lifecycle history, and optimistic version persistence | Restart behavior is also exercised at the application level. |
| `persistence.JdbcCertificateRepository` | Durable, replayable draft certificate storage and verification lookup | Restart behavior is also exercised at the application level. |
| `persistence` repository ports | Typed persistence contracts consumed by the service layer | Covered without a database by `RepositoryContractTest`. |
| `Store` | Repository-backed application behavior and process-local authentication sessions | The service keeps tokens in memory by scope. |
| `ApiController` optimistic PUT | `If-Match` parsing and stale-write HTTP response behavior | Limited API contract change for this slice. |

## Test map (type → tests)

| Production type | Test class / method (`src/test`) | Type | AC / ticket | Error code / operationId | Status |
|---|---|---|---|---|---|
| `JdbcUserRepository` | `JdbcUserRepositoryTest` | PostgreSQL integration | AC-16.1 / dev-002 | persistent user creation and lookup | done |
| `JdbcApplicationRepository` | `JdbcApplicationRepositoryTest`; `PersistenceRestartTest` | PostgreSQL integration; restart integration | AC-16.1, AC-18.2 / dev-002 | durable application, history, and version state | done |
| `JdbcCertificateRepository` | `JdbcCertificateRepositoryTest`; `PersistenceRestartTest` | PostgreSQL integration; restart integration | AC-16.1, AC-18.2 / dev-002 | durable draft-certificate and verification lookup | done |
| Repository ports | `RepositoryContractTest` | Unit contract | AC-18.4 / dev-002 | typed adapter boundary | done |
| `Store` | `AuthApiTest`; `EndToEndApiTest`; `StoreOptimisticUpdateTest` | HTTP integration; deterministic unit concurrency | AC-2.3, PIN-1, PIN-3 / dev-002 | login/session behavior; prototype workflow; future-version race rejection | done |
| `ApiController` optimistic PUT | `OptimisticUpdateApiTest` | HTTP integration | AC-2.3 / dev-002 | `PUT /api/applications/{id}` missing, malformed, out-of-range, stale, and successful preconditions | done |

## `src/test/` layout

```text
backend/src/test/java/com/automarriage/
  AuthApiTest.java
  EndToEndApiTest.java
  OptimisticUpdateApiTest.java
  PersistenceRestartTest.java
  PostgresIntegrationTest.java
  StoreOptimisticUpdateTest.java
  persistence/
    JdbcApplicationRepositoryTest.java
    JdbcCertificateRepositoryTest.java
    JdbcUserRepositoryTest.java
    RepositoryContractTest.java
```

## Environments

Tests use Testcontainers PostgreSQL. The application runs Flyway migrations against
the container rather than relying on H2 compatibility mode. Local Compose uses a
separate persisted PostgreSQL volume for operator runs.

## Entry / exit criteria

- Every production adapter or service in this delivery slice has mapped, completed test evidence.
- Tests invoke real production types against PostgreSQL where persistence behavior is asserted.
- Supplied central verification evidence reports 27 tests, zero failures, and zero errors.

## Risks / deferred items

Bearer tokens remain memory-resident. Production OTP and identity/access,
object storage, OCR, signing/legal issuance, and government integrations remain
open implementation gaps; see `docs/implementation/gaps.md`. That durable register
also records the low-severity technical debt deferred from final review, including
read consistency, test-harness lifecycle/configuration, defense-in-depth, and
concurrency-test gaps.
