# DEV-003 delivery context

DEV-003 replaces unrestricted citizen application maps with an immutable, versioned `ApplicationDraft`. Drafts are persisted inside a version-1 JSONB envelope while relational columns remain authoritative for identity, ownership, lifecycle, timestamps, history, and optimistic version.

The public API accepts and returns typed draft content. Create and update validate all supplied values, update is a complete editable-draft replacement guarded by quoted `If-Match`, and the citizen list endpoint returns only summary data. Unknown client fields are rejected and internal retained legacy data is never exposed.

The payload codec reads the current envelope and the unversioned prototype format. Known prototype fields are mapped into typed sections; every remaining value is retained internally. Unsupported future schema versions fail explicitly without rewriting stored JSON.

Scope excludes the Flutter wizard, uploads, OCR, authentication changes, and submission-readiness redesign. `LegacySubmissionCompatibility` is temporary and preserves only the prototype submission behavior already supported before DEV-003.

Verification on 2026-08-09: 41 backend tests passed with zero failures and zero errors against PostgreSQL 17 Testcontainers. The OpenAPI contract is published at `/v3/api-docs`.
