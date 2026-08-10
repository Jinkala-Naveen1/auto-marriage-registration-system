# DEV-004 context — Submission readiness and lifecycle

## Status

Complete on 2026-08-10.

## Delivered

- Typed, deterministically ordered submission-readiness violations.
- Closed lifecycle transitions by source state, target state, and actor role.
- PostgreSQL transition compare-and-set on ID, version, and source status.
- Transactional submission orchestration with durable canonical-response replay.
- Transaction-scoped same-key serialization for concurrent retries.
- Required `If-Match` and `Idempotency-Key` HTTP preconditions.
- Stable readiness, lifecycle, stale-version, invalid-key, and key-reuse errors.
- Restart, concurrency, prototype-compatibility, HTTP, and OpenAPI evidence.

## Boundaries retained

Documents, declarations, production identity, digital signing, and government integrations
remain follow-on capabilities. Submission evaluates only the currently approved typed draft
and witness data. No automated path can approve or reject an application.

## Verification

See `test-plan-dev.md` for the production-type-to-test map and the final command evidence.
