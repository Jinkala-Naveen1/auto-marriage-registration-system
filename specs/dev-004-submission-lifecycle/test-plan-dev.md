# DEV-004 developer test plan

## Scope

PostgreSQL 17 Testcontainers tests verify submission readiness, lifecycle authorization,
source-state compare-and-set, durable idempotency, HTTP preconditions, stable errors,
concurrency, restart replay, prototype compatibility, and OpenAPI publication.

## Traceability

| Production area | Primary evidence |
|---|---|
| `SubmissionReadinessService` | `SubmissionReadinessServiceTest` |
| `ApplicationLifecycle` | `ApplicationLifecycleTest` |
| `JdbcApplicationRepository.transition` | `JdbcApplicationRepositoryTest`, `RepositoryContractTest` |
| `JdbcIdempotencyRepository` | `JdbcIdempotencyRepositoryTest` |
| `SubmissionService` | `SubmissionServiceTest` |
| `ApiController.submit` and stable errors | `SubmissionApiTest` |
| Canonical replay after restart | `PersistenceRestartTest` |
| Prototype JSON compatibility | `EndToEndApiTest` |
| Submission OpenAPI contract | `ApplicationOpenApiTest` |
| Optimistic update versus lifecycle transition | `StoreOptimisticUpdateTest` |

## Required verification

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
docker compose config --quiet
git diff --check
```

## Verification result

On 2026-08-10, the Maven suite completed with **71 tests, 0 failures, 0 errors,
and 0 skipped** against PostgreSQL 17 Testcontainers. `docker compose config --quiet`
and `git diff --check` are required to remain clean at handoff.
