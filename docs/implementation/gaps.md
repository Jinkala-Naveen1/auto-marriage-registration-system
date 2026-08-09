# Implementation gaps

This register records intentional omissions and unresolved production-readiness
work for the Auto Marriage Registration System. It is synchronized for
`dev-002-platform-foundation-persistence` on 2026-08-09.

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

## Update policy

Add a row for a newly discovered intentional omission or unresolved finding. Close
a row only with linked, executable evidence and a synchronized documentation
update.
