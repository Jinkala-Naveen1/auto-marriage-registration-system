# Citizen Application Form and Drafts Design

## Purpose

Deliver a typed, resumable citizen marriage-application draft contract without
expanding into uploads, OCR, submission-policy redesign, registrar workflows, or
production authentication.

The authoritative functional baseline is
`docs/requirements/functional-areas/Citizen Application Draft Requirements.md`.

## Approved approach

Use typed API and domain models backed by the existing PostgreSQL JSONB payload.
This provides stable validation and frontend contracts without prematurely
normalizing every form section into separate tables.

## Architecture

- Replace unrestricted application request/response maps with typed draft models.
- Model application metadata, bride, groom, marriage, addresses, witnesses, and
  progress as independently testable nested types.
- Keep application identity, ownership, lifecycle status, optimistic version,
  history, and timestamps as server-owned metadata.
- Serialize typed editable content into `marriage_applications.payload`.
- Include a payload `schemaVersion` and a deterministic compatibility mapper for
  existing prototype drafts.
- Return lightweight typed summaries from the citizen list endpoint.

## Data flow

1. A citizen creates an empty or partially populated draft.
2. The service validates supplied values and persists a canonical versioned payload.
3. The client edits one or more steps and sends the complete editable draft with
   the current quoted version in `If-Match`.
4. The service verifies ownership, editable status, schema compatibility, field
   validity, and optimistic version before one atomic update.
5. The canonical saved draft and advanced version are returned.
6. A later read reconstructs the typed response and saved progress from PostgreSQL.

## Validation and errors

Draft saves allow incomplete sections. Every supplied value must still satisfy
its field-level constraints. Cross-field checks run when all required operands
are available. Errors use stable codes and field paths, including indexed witness
paths. Unknown properties and server-owned fields are rejected. Unicode input is
supported without English-only validation assumptions.

Stale updates return HTTP 409 and never consume a newer version. Ownership
failures do not expose another citizen's draft. Unsupported schema versions fail
explicitly without mutating stored content.

## API surface

- `POST /api/applications`: create a typed draft.
- `GET /api/applications/{id}`: retrieve the complete typed draft.
- `GET /api/applications/mine`: retrieve lightweight summaries.
- `PUT /api/applications/{id}`: replace editable draft content with `If-Match`.

OpenAPI is the source of truth for nested objects, enums, constraints, and error
responses. Existing submission endpoints remain compatibility-only until the
submission-readiness capability is designed.

## Testing strategy

- Unit tests for nested field and cross-field validation.
- Mapping tests for current and prototype payload shapes.
- PostgreSQL tests for typed JSONB round trips and schema versions.
- API tests for partial drafts, resume, ownership, canonical responses, and errors.
- Deterministic optimistic-concurrency tests for simultaneous autosaves.
- OpenAPI contract tests matching the implemented models.

## Explicit exclusions

Document uploads, object storage, OCR, declarations, submission completeness,
registrar review changes, certificates, frontend wizard implementation, and
authentication changes are not part of this capability.
