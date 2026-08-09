# DEV-004 Submission Readiness and Lifecycle Hardening Design

## Goal

Replace prototype submission checks with a typed, testable submission-readiness capability and harden application lifecycle transitions against stale, invalid, and replayed operations.

DEV-004 retains the current lifecycle states:

`DRAFT → SUBMITTED → CORRECTION_REQUESTED | APPROVED | REJECTED`

Resubmission transitions `CORRECTION_REQUESTED → SUBMITTED`. Introducing `UNDER_REVIEW` is deferred because it would expand API, migration, registrar-queue, and frontend compatibility scope.

## Scope

DEV-004 includes:

- Typed submission-readiness evaluation using currently modeled application and witness data.
- Stable, sorted readiness violations with public field paths.
- Required quoted `If-Match` and opaque `Idempotency-Key` submission headers.
- Durable, replay-safe submission idempotency.
- An explicit lifecycle transition policy by source state and actor role.
- PostgreSQL transition predicates covering ID, version, and expected source state.
- Atomic submission transition, history append, and idempotency-result persistence.
- Removal of `LegacySubmissionCompatibility`.
- OpenAPI, tests, operator documentation, and gap-register synchronization.

DEV-004 excludes uploads, object storage, malware scanning, OCR, declarations, identity-provider changes, new lifecycle states, registrar workflow redesign, certificate signing, and legal-policy invention.

## Architecture

### Submission readiness

`SubmissionReadinessService` is a pure domain service. It accepts the complete `ApplicationDraft`, reuses the existing draft validation rules, evaluates submission-only requirements, and returns deterministic `SubmissionViolation(code, field, message)` values sorted by field and code. It neither loads nor persists applications.

The service requires:

- Bride and groom legal names.
- Bride and groom birth dates.
- Marriage date, venue, and place.
- At least two witnesses.
- A legal name for every supplied witness.
- Both parties to be at least 18 on the marriage date.
- No unresolved standard draft-validation violations.

Identity metadata, mobile numbers, full postal addresses, documents, and declarations remain optional until their policies are approved.

### Lifecycle policy

`ApplicationLifecycle` owns the closed transition table and actor requirements. Callers ask it to authorize a transition; they do not reproduce status checks. Invalid transitions raise `InvalidLifecycleTransitionException` with a stable public error code.

The existing states and supported transitions remain unchanged. Only citizens may submit or resubmit their own applications. Registrar correction, approval, and rejection paths retain their current role restrictions. Automated code cannot approve or reject an application.

### Submission orchestration

`SubmissionService` coordinates submission in this order:

1. Verify the authenticated actor is a citizen and owns the application.
2. Validate the quoted `If-Match` version and the `Idempotency-Key` syntax.
3. Resolve any durable idempotency record for the actor, operation, and key.
4. Return the original canonical result for an identical completed replay.
5. Reject the same key with a different request fingerprint.
6. Load the current application and verify the expected version.
7. Authorize the lifecycle transition.
8. Evaluate submission readiness.
9. Atomically transition to `SUBMITTED`, append history, and persist the idempotent result.
10. Return the canonical `ApplicationResponse`.

`Store` remains the application facade used by the HTTP controller but delegates submission behavior to these focused components.

## API contract

`POST /api/applications/{id}/submit` requires:

```http
If-Match: "3"
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
```

The key is an opaque client value containing 8–128 ASCII letters, digits, `.`, `_`, `:`, or `-`. The API will never interpret embedded business meaning.

The request fingerprint covers the operation, application ID, actor ID, and expected version. A completed replay with the same fingerprint returns the original successful result even though the application has already entered `SUBMITTED`. Reusing the key for a different fingerprint returns HTTP 409 `IDEMPOTENCY_KEY_REUSED`.

Submission readiness failures return HTTP 400:

```json
{
  "code": "SUBMISSION_NOT_READY",
  "message": "Application is not ready for submission",
  "errors": [
    {
      "code": "REQUIRED_FOR_SUBMISSION",
      "field": "marriage.venue",
      "message": "Marriage venue is required for submission"
    }
  ]
}
```

Other stable failures distinguish missing or malformed preconditions, stale versions, invalid lifecycle transitions, idempotency-key reuse, authentication, and ownership failures.

## Persistence and transactions

A Flyway migration adds a submission-idempotency table containing:

- Actor ID.
- Operation name.
- Idempotency key.
- Request fingerprint.
- Application ID.
- Resulting application version.
- Processing state (`PENDING` or `COMPLETED`).
- Canonical successful response JSON.
- Creation and completion timestamps.

A unique constraint on actor, operation, and key prevents duplicate ownership of a key. The successful response snapshot is written in the same transaction as the transition so later lifecycle changes cannot alter the result returned by a replay. The snapshot is internal idempotency evidence, not an additional mutable application authority.

Submission runs in one Spring transaction. The application update uses a predicate on application ID, expected version, and expected source status. History and completed idempotency state commit with the transition. A competing version or source-state change produces no duplicate transition.

The repository transition boundary will distinguish a missing application from a stale version or invalid source state where the HTTP contract requires different stable failures. It must not trust caller-provided `from` status without enforcing it in SQL.

## Prototype compatibility

The payload codec continues to map unversioned prototype JSON into typed draft fields and retain unmapped values. Submission no longer reads prototype-only `documentTypes` or other retained keys. A stored prototype draft can submit only when its mapped typed fields satisfy the new readiness rules.

`LegacySubmissionCompatibility` is removed after replacement coverage proves the new service handles both current envelopes and mapped prototype drafts.

## Concurrency and replay behavior

- A stale `If-Match` value cannot submit a newer draft.
- Two different idempotency keys racing on the same version produce exactly one transition; the loser receives the stable stale-version response.
- Two identical requests sharing a key converge on one stored result; a concurrent loser reloads the completed record and returns its canonical response.
- A retry after process restart resolves the persisted result.
- Reusing a completed key for another application or version is rejected.
- Correction resubmission uses a new operation attempt and follows the same readiness and replay rules.

## Testing

Test-first implementation will cover:

- Every readiness requirement independently, including exact stable paths and ordering.
- Under-18 calculations on the marriage date and boundary-age cases.
- Allowed and forbidden lifecycle transitions by actor role.
- Successful submission with both headers.
- Missing and malformed `If-Match` and `Idempotency-Key` headers.
- Identical replay, mismatched replay, and restart replay.
- Concurrent same-key and different-key submissions.
- PostgreSQL source-state and expected-version predicates.
- Correction resubmission.
- Mapped prototype readiness without prototype-only document requirements.
- OpenAPI header, error, and response schemas.
- The full PostgreSQL 17 regression suite and `docker compose config --quiet`.

## Delivery boundaries and follow-on work

DEV-004 closes the submission-readiness redesign and transition-defense gaps for currently modeled data. Document evidence and declarations remain explicit follow-on capabilities because their required types and policies are not yet approved. Production authentication, legal signing, and government integrations remain separate approved-provider work.
