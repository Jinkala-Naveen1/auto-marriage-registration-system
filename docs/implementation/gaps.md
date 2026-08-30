# Implementation gaps

This register records intentional omissions and unresolved production-readiness
work for the Auto Marriage Registration System. It is synchronized for
`dev-006-frontend-backend-integration` and `dev-007-document-evidence-workflow` on 2026-08-22.

| ID | Severity | Area | Related | Status | Notes |
|----|----------|------|---------|--------|-------|
| GAP-001 | Resolved | Domain persistence | AC-16.1 | **RESOLVED** | PostgreSQL is authoritative for users, marriage applications, lifecycle history, and draft certificates. `PersistenceRestartTest` proves those records survive a Spring context restart against the same PostgreSQL instance. |
| GAP-002 | Resolved | Durable session revocation | PIN-3 | **RESOLVED** | PostgreSQL-backed `auth_sessions` store only credential and CSRF hashes with idle/absolute expiry and revocation state. `AuthenticationPersistenceTest` proves a session resolves from a second Spring context; `AuthenticationServiceTest`, `WebAuthenticationApiTest`, and `MobileAuthenticationApiTest` prove immediate, durable logout/revocation behavior. |
| GAP-003 | Security | Local development OTP provider | PIN-3 | **OPEN** | OTP `123456` is retained only for explicit local/test development. Production defaults disable the provider, and `OtpProviderConfigurationTest` proves an external provider replaces the unavailable fallback. |
| GAP-004 | Security | Approved production identity provider | dev-005 follow-on | **OPEN** | An approved production OTP/identity provider and its operational assurance are still required before production use. DEV-005 provides the durable challenge/session boundary but does not approve or integrate that provider. |
| GAP-005 | Product | Object storage | dev-002 out of scope | **OPEN** | Application documents are not stored in production object storage. |
| GAP-006 | Product | OCR | Demo scope | **RESOLVED FOR DEMO** | English PNG/JPEG/PDF extraction now runs through local Tesseract, persists immutable review candidates, and updates owned drafts only after explicit reviewed confirmation. Production identity assurance and managed object storage remain out of scope. |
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
| GAP-018 | Resolved | Frontend-backend convergence | DEV-006, FE-FND-12, FE-FND-13 | **RESOLVED** | DEV-006 uses the generated OpenAPI contract, credentialed browser requests, HttpOnly session plus CSRF cookie/header handling, session restoration, stable error mapping, and backend dashboard summaries. `securityRegression.test.ts`, backend web-auth/CSRF tests, 8 deterministic Playwright cases, and the live login/reload/dashboard/logout journey provide executable evidence. |
| GAP-019 | Resolved | Evidence workflow metadata | DEV-007 | **RESOLVED** | PostgreSQL-backed evidence metadata, declarations, registrar review, correction/resubmission, optimistic races, restart durability, and approval gates are covered by focused and end-to-end tests. This does not resolve GAP-005, GAP-006, or GAP-007. |

## Update policy

Add a row for a newly discovered intentional omission or unresolved finding. Close
a row only with linked, executable evidence and a synchronized documentation
update.
