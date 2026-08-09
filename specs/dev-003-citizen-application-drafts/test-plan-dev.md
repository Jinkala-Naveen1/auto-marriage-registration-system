# Developer test plan — dev-003 Citizen Application Drafts

**Track:** Dev
**Result:** 41 tests, zero failures, zero errors against PostgreSQL 17

## Production type to executable evidence

| Production type | Responsibility | Tests |
|---|---|---|
| `draft.ApplicationDraft` and nested records | Typed partial-draft contract and closed progress vocabulary | `DraftValidationServiceTest`, `ApplicationDraftApiTest` |
| `draft.DraftValidationService` | Supplied-field and cross-field validation with stable sorted violations | `DraftValidationServiceTest`, `ApplicationDraftApiTest` |
| `draft.ApplicationPayloadCodec` | Current envelope round-trip, prototype mapping, retained legacy values, unsupported-version failure | `ApplicationPayloadCodecTest`, `JdbcApplicationRepositoryTest` |
| `persistence.JdbcApplicationRepository` | Typed JSONB persistence, owner queries, editable-state and optimistic-version predicates | `JdbcApplicationRepositoryTest`, `RepositoryContractTest` |
| `api.ApplicationResponse`, `ApplicationSummary`, `ApiError` | Typed full responses, privacy-safe lists, stable request/validation errors | `ApplicationDraftApiTest`, `ApplicationOpenApiTest` |
| `Store` | Whole-draft replacement, ownership, validation, resume, concurrency, and compatibility orchestration | `EndToEndApiTest`, `StoreOptimisticUpdateTest`, `PersistenceRestartTest` |
| `LegacySubmissionCompatibility` | Temporary support for previously stored prototype submissions | `EndToEndApiTest.storedPrototypeDraftCanFollowItsExistingSubmissionPath` |
| `ApiController` | Strict typed binding and quoted `If-Match` behavior | `ApplicationDraftApiTest`, `OptimisticUpdateApiTest` |
| OpenAPI generation | Nested schemas, limits, errors, and update precondition documentation | `ApplicationOpenApiTest` |

## Acceptance coverage

- Empty and partial drafts save successfully; invalid supplied values return stable field errors.
- Current and prototype JSONB payloads load without recognized-value loss.
- Unknown request fields are rejected.
- Ownership and editable-state checks remain enforced.
- Stale autosaves cannot overwrite newer state.
- List responses omit full identity and address content.
- PostgreSQL restart and OpenAPI contracts are executable tests.

## Verification commands

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
docker compose config --quiet
```
