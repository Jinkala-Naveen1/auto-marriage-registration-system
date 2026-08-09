# Spec: dev-002 — Platform Foundation and PostgreSQL Persistence

status: approved
type: brownfield-enhancement
ticket: dev-002
opened: 2026-08-09

## References

prd: `docs/requirements/functional-areas/Backend Platform Requirements.md`
solution-doc: none
implementation-plan: `docs/superpowers/plans/2026-08-09-platform-foundation-postgresql-persistence.md`
--tests: dev
--threshold: 95

## Scope

### Delivery slice

- **This ticket delivers:** Flyway-managed PostgreSQL persistence for prototype users, marriage applications, lifecycle history, and draft certificates, plus optimistic application updates and PostgreSQL-backed verification tests.
- **Hard dependencies:** Reviewed `dev-001` backend requirements baseline (pending Product / Government programme owner approval) and an available PostgreSQL-compatible Docker runtime for integration tests.
- **Enables later:** Production identity/access, normalized domain modeling, documents/OCR, registrar workflow expansion, audit hardening, certificate signing, and operational scaling.
- **Persistence mode:** `flow-forward` — runtime state moves from process memory to durable PostgreSQL storage.

### In scope

- AC-16.1: durable PostgreSQL state and Flyway schema evolution.
- AC-2.3: optimistic concurrency rejects stale application updates.
- AC-18.2: integration tests exercise migrations and persistence against PostgreSQL.
- AC-18.4: implementation, tests, gaps, and dependent documentation remain synchronized.
- Preserve current `/api` paths and response fields except for adding the application `version` field, returning `updatedAt` consistently on application records, and requiring `If-Match` on application PUT.
- Keep bearer tokens process-local during this slice while persisting stable user identities.

### Out of scope

- Production OTP, token persistence, refresh tokens, token expiry, session revocation, or official identity-provider integration.
- Normalizing all flexible application payload fields into their final production domain schema.
- Object storage, OCR, configurable validation, office-scoped authorization, production audit hardening, digital signatures, or legal certificate issuance.
- Autonomous approval or any expansion of registrar authority.

## Acceptance criteria

| AC ID | Statement | Status | Notes |
|---|---|---|---|
| AC-16.1 | Users, marriage applications, lifecycle history, and draft certificates survive backend context restart because PostgreSQL is authoritative and Flyway manages the schema. | active | Verified with the same PostgreSQL container across two application contexts. |
| AC-2.3 | A stale application update is rejected with HTTP 409 and cannot overwrite a newer version. | active | PUT requires a quoted numeric `If-Match`; missing header returns 428 and malformed header returns 400. |
| AC-18.2 | Repository, migration, restart, and API tests run against PostgreSQL rather than H2 compatibility mode. | active | Testcontainers PostgreSQL is the integration harness. |
| AC-18.4 | README, Dev-track mappings, implementation gaps, and live context are synchronized with verified behavior. | active | `docs/context.md` changes only during `/sdlc.sync`. |
| PIN-1 | Existing `/api` routes and response fields remain compatible, except for the explicit version/`updatedAt`/If-Match additions. | active | Current API tests remain green after migration. |
| PIN-2 | Registrar approval remains explicit and only creates a draft certificate; no legal-validity claim is introduced. | active | Existing prototype disclaimer remains. |
| PIN-3 | Bearer tokens remain process-local and development OTP behavior remains unchanged in this persistence slice. | active | Identity hardening is a separate capability. |

## Impact flags

no-structural-change: false
no-api-change: false

Structural change is required for persistence ports, JDBC adapters, migrations, and transactional application-service behavior. The API change is limited to optimistic update versioning on application PUT.

## Assumptions

- `dev-002` is the accepted sequential ticket ID based on the user’s instruction to continue with the recommendation.
- PostgreSQL 17 is the target integration database already declared by Docker Compose.
- JSONB is an interim persistence boundary for flexible prototype payload fields; it is not a decision that all final production domain data remains denormalized.
- Current HTTP behavior is a compatibility baseline, not proof of full production requirements compliance.

## Clarified decisions

| ID | Question | Decision |
|---|---|---|
| Q1 | Which capability should be implemented first after the backend requirements baseline? | Platform foundation and PostgreSQL persistence. |
| Q2 | Which execution mode should be used? | Subagent-driven development with per-task review gates. |

## Open questions

None blocking this delivery slice.

## Out-of-scope items (explicit)

- Identity/session hardening: separate identity/access ticket.
- Final domain normalization: separate application-domain design ticket.
- Production integrations and legal controls: separate approved capability tickets.
