# Final fix report — optimistic concurrency and PostgreSQL 17

## Delivery state

- Branch: `feature/dev-002-platform-foundation-persistence`
- Requested base: `076961a`
- Implementation commit: `ad7a393` (`fix: close optimistic application update race`)
- Scope: the two mandatory final-review findings plus three narrow documentation/test minors.
- Public `/api` paths and registrar authority are unchanged.

## Root cause

`Store.update` loaded application snapshot version N and correctly checked that
the snapshot was editable, but it passed the independently supplied `If-Match`
value to `ApplicationRepository.updatePayload`. A future header N+1 could pause
after reading N, allow a concurrent submission to advance the database row to
N+1, and then use N+1 as its SQL compare-and-set value. The update would succeed,
replace the payload on the newly submitted application, and advance it again to
N+2.

The defect was introduced when optimistic HTTP preconditions were added: the
repository argument changed from `current.version()` to `expectedVersion`
without first proving those values were equal.

## RED

The regression test was written before the production fix. It uses an
input-sensitive in-memory `ApplicationRepository` and latches to make the race
deterministic:

1. A future-version update captures a DRAFT snapshot at version 0 and pauses.
2. A real `Store.submit` call wins, leaving the repository at SUBMITTED/version 1.
3. The future-version request resumes with `If-Match: 1`.
4. The request must return conflict, and a reload must still show the winning
   SUBMITTED/version-1 state and payload.

Command:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=StoreOptimisticUpdateTest test
```

Pre-fix result: **BUILD FAILURE**, 1 test run, 1 failure, 0 errors. The assertion
reported `Expecting code to raise a throwable`, proving that the future request
completed successfully and consumed the concurrent submission's version.

`JdbcApplicationRepositoryTest.updatePayloadRejectsMatchingVersionAfterApplicationIsSubmitted`
was also authored in the RED stage to exercise the SQL defense. Its database
execution could not be observed locally because the sandbox denied access to the
Docker named pipe before Spring or the test method started; central PostgreSQL
execution remains required.

## GREEN implementation

- `Store.update` rejects every `expectedVersion` unequal to the loaded
  `current.version()` before copying or merging the payload.
- `Store.update` always passes `current.version()` to repository CAS.
- `JdbcApplicationRepository.updatePayload` now requires both the matching
  version and an editable database status (`DRAFT` or `CORRECTION_REQUESTED`).
  A transition that wins after the service snapshot therefore defeats the
  payload update even if a future service regression reappears.
- The deterministic race test reloads after the 409 and proves that the winning
  submitted status, payload, and version are unchanged.
- Existing missing-header 428, malformed-header 400, and stale-version 409 tests
  remain present. An out-of-range quoted long case was added and expects 400.
- The Testcontainers image is aligned with the approved spec and Compose target:
  `postgres:17-alpine`.

## Files changed

### Production

- `backend/src/main/java/com/automarriage/Store.java`
- `backend/src/main/java/com/automarriage/persistence/JdbcApplicationRepository.java`

### Tests and harness

- `backend/src/test/java/com/automarriage/StoreOptimisticUpdateTest.java`
- `backend/src/test/java/com/automarriage/persistence/JdbcApplicationRepositoryTest.java`
- `backend/src/test/java/com/automarriage/OptimisticUpdateApiTest.java`
- `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`

### Authority/evidence documentation

- `specs/dev-002-platform-foundation-persistence/spec.md`
- `specs/dev-002-platform-foundation-persistence/test-plan-dev.md`
- `.superpowers/sdd/2026-08-09-platform-foundation-postgresql-persistence/final-fix-report.md`

## Verification evidence

### Passed locally

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -DskipTests test-compile
```

Result: **BUILD SUCCESS**. All 14 main sources and 10 test sources compile for
Java 21. Maven retains an existing unchecked-operations compiler note for
`AuthApiTest`; no compilation error was reported.

```powershell
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=StoreOptimisticUpdateTest,RepositoryContractTest' test
```

Fresh final result: **BUILD SUCCESS**, 2 tests run, 0 failures, 0 errors, 0
skipped.

```powershell
git diff --cached --check
```

Result before implementation commit: exit 0. Only the eight explicitly named
implementation/test/spec files were staged. Unrelated untracked files and
directories were not staged or modified.

### PostgreSQL 17 execution pending centrally

Attempted locally:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcApplicationRepositoryTest#updatePayloadRejectsMatchingVersionAfterApplicationIsSubmitted' test
```

Result: Testcontainers failed during static container initialization with
`java.nio.file.AccessDeniedException: \\.\pipe\docker_engine`; 0 test failures
and 1 environment/bootstrap error. The repository test body did not run. No new
permission was requested, as required.

The controller should run both commands with its existing Docker access:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=PostgresIntegrationTestSmokeTest,JdbcApplicationRepositoryTest,PersistenceRestartTest,OptimisticUpdateApiTest' test
.\backend\mvnw.cmd -f backend\pom.xml test
```

Together these verify Flyway migration on PostgreSQL 17, the editable-status SQL
predicate, restart durability, missing/malformed/out-of-range/stale/successful
optimistic API behavior, and the complete backend suite.

## Minor findings

### Fixed in this wave

- Added out-of-range `If-Match` API coverage for HTTP 400.
- Corrected the approved spec wording to acknowledge the consistently returned
  application `updatedAt` field as well as `version` and `If-Match`.
- Added `RepositoryContractTest` and `StoreOptimisticUpdateTest` to the Dev test
  inventory and cross-referenced this deferred-risk report.

### Deferred for final adjudication

- **Application/history read consistency:** the row and history queries use
  separate statement snapshots. A reliable correction needs an explicit
  isolation or single-query design and database-backed concurrency tests; it is
  not a safe incidental annotation under PostgreSQL READ COMMITTED.
- **Externally supplied `api.version`:** the shared test base still overwrites
  this JVM-global value. Changing shared initialization/order needs a dedicated
  harness test and is unrelated to the two blockers.
- **Singleton container cleanup:** lifecycle currently relies on Ryuk. Replacing
  that safely requires suite-scoped ownership so one subclass cannot stop the
  container while other contexts still need it.
- **Repository fake input sensitivity:** the new race fake validates IDs,
  versions, owners, and state changes, but the older broad
  `RepositoryContractTest` fakes remain intentionally shallow. Refactoring all
  of them is separate test-support work.
- **Transition `from` status predicate:** the transition SQL still trusts the
  caller-supplied `from` value and checks only ID/version. Adding a status CAS
  changes lifecycle behavior and deserves its own regression tests.
- **Simultaneous `createDraft`:** no concurrent certificate-creation test was
  added; this needs PostgreSQL-backed orchestration around the unique
  application constraint.

## Self-review

- Re-read the mandatory brief and approved `dev-002` spec after implementation.
- Confirmed the snapshot-version equality check occurs before payload copying
  and merging.
- Confirmed repository CAS receives `current.version()`, not the raw header.
- Confirmed the SQL defense accepts both editable statuses and rejects every
  non-editable status through the same stale/conflict path.
- Mutation check: removing the service equality guard makes
  `futureVersionCannotConsumeAConcurrentSubmission` fail with the recorded RED;
  removing the SQL status predicate makes the new JDBC submitted-state test
  fail when PostgreSQL execution is available.
- Confirmed the race test reloads through the production `Store.get` path rather
  than asserting only on fake calls.
- Confirmed no route, authorization, approval, certificate-validity, or token
  behavior was changed.
- Confirmed the implementation commit contains exactly the eight scoped files;
  unrelated untracked workspace content remains untouched.

## Remaining concern

The code-level and non-Docker evidence is complete, but this worker cannot claim
PostgreSQL 17 migration, restart, API, or full-suite success until the controller
runs the pending commands with Docker named-pipe access.
