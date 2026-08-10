# Implementation gaps

This register records intentional omissions and unresolved production-readiness
work for the Auto Marriage Registration System. It is synchronized for
`dev-004-submission-lifecycle` on 2026-08-10.

| ID | Severity | Area | Related | Status | Notes |
|----|----------|------|---------|--------|-------|
| GAP-001 | Resolved | Domain persistence | AC-16.1 | **RESOLVED** | PostgreSQL is authoritative for users, marriage applications, lifecycle history, and draft certificates. `PersistenceRestartTest` proves those records survive a Spring context restart against the same PostgreSQL instance. |
| GAP-002 | Security | Bearer tokens | PIN-3 | **OPEN** | Bearer tokens are held in process memory. Restarting the backend invalidates sessions; token persistence, refresh, expiry, and revocation are outside this slice. |
| GAP-003 | Security | Development OTP | PIN-3 | **OPEN** | OTP `123456` remains a development-only mechanism and is not production authentication. |
| GAP-004 | Security | Production identity and access | dev-002 out of scope | **OPEN** | An approved production identity-provider, stronger authentication, session lifecycle, and access hardening capability is still required. |
| GAP-005 | Product | Object storage | dev-002 out of scope | **OPEN** | Application documents are not stored in production object storage. |
| GAP-006 | Product | OCR | dev-002 out of scope | **OPEN** | No OCR or automated document extraction is implemented. |
| GAP-007 | Legal / security | Signing and legal issuance | PIN-2 | **OPEN** | Draft certificates are not digitally signed and do not establish legal certificate validity. |
| GAP-008 | Integration | Government integrations | dev-002 out of scope | **OPEN** | Government identity, registration, and other official integrations are not implemented. |
| GAP-009 | Low | Application read consistency | dev-002 final review | **OPEN** | An application row and its history are loaded by separate statements under PostgreSQL READ COMMITTED. A single-query or explicit-isolation design is deferred; the prototype risk is limited to a mixed read during a concurrent transition. |
| GAP-010 | Low | Test configuration | dev-002 final review | **OPEN** | `PostgresIntegrationTest` sets the JVM-global `api.version` test default without preserving an externally supplied value. This affects harness configurability, not production API versioning. |
| GAP-011 | Low | Testcontainer lifecycle | AC-18.2 | **OPEN** | The shared manually started PostgreSQL test container relies on Ryuk for cleanup. Explicit suite-owned cleanup is deferred to avoid one test context stopping a container still used by another. |
| GAP-012 | Resolved | Repository test doubles | AC-18.4 | **RESOLVED** | DEV-003 repository fakes enforce application IDs, owners, expected versions, and lifecycle states; `RepositoryContractTest` and `StoreOptimisticUpdateTest` provide executable evidence. |
| GAP-013 | Resolved | Transition defense in depth | AC-2.3 | **RESOLVED** | Transition SQL predicates on application ID, expected version, and expected source status. Repository, lifecycle, and concurrent submission tests provide executable evidence. |
| GAP-014 | Low | Certificate concurrency coverage | PIN-2 | **OPEN** | The database unique constraint prevents multiple draft certificates for one application, but no simultaneous `createDraft` integration test currently exercises the collision path. |
| GAP-015 | Product | Citizen draft wizard | dev-003 out of scope | **OPEN** | The backend exposes the typed resumable draft contract, but the Flutter multi-step wizard is deferred to a frontend delivery slice. |
| GAP-016 | Resolved | Submission readiness | dev-004 | **RESOLVED** | Typed readiness rules, stable field violations, actor-aware lifecycle checks, and transactional durable idempotency replace the temporary compatibility path. Document and declaration policies remain separately open under GAP-005 and the requirements baseline. |
| GAP-017 | Data | Future draft schema migration | dev-003 compatibility boundary | **OPEN** | The codec supports current version 1 plus the unversioned prototype shape. Migration from future versioned schemas requires an explicit new codec path before those schemas are accepted. |
| GAP-018 | Integration / security | Frontend-backend convergence | FE-FND-12, FE-FND-13 | **OPEN** | `frontend-01` uses typed deterministic frontend mocks only. A later convergence ticket must adopt the authoritative generated OpenAPI client and validate backend paths, schemas, error-code mapping, HttpOnly-cookie attributes, CSRF behavior, session expiry/logout, and integrated browser tests. |

## Update policy

Add a row for a newly discovered intentional omission or unresolved finding. Close
a row only with linked, executable evidence and a synchronized documentation
update.
