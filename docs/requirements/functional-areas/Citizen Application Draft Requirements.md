# Citizen Marriage Application Draft Requirements

## Document control

| Field | Value |
|---|---|
| Title | Citizen Marriage Application Form and Draft Requirements |
| Functional area | Citizen application preparation |
| Version | 1.0 |
| Status | Draft for review |
| Owner | Product / Government programme owner |
| Last updated | 2026-08-09 |

## 1. Objective

Define the functional requirements for a citizen to create, edit, autosave, and
resume a structured marriage-application draft. This capability refines AC-2.1
and AC-3.1 through AC-3.3 of the backend platform baseline. It does not deliver
document uploads, OCR, declarations, submission-readiness policy, registrar
review changes, or production authentication.

## 2. Scope

### 2.1 Included

- Typed bride, groom, marriage, address, witness, and draft-progress data.
- Creation of an empty or partially populated draft.
- Incremental saves and restoration of incomplete drafts.
- Citizen ownership enforcement and mutable-state enforcement.
- Field-level validation for values supplied during draft editing.
- Optimistic concurrency for manual saves and autosaves.
- Versioned draft schemas and compatibility for existing prototype drafts.
- Lightweight application summaries for the citizen dashboard.

### 2.2 Excluded

- Evidence upload, object storage, malware scanning, and document metadata.
- OCR or automated extraction.
- Declarations, submission completeness, idempotent submission, and legal-age
  policy changes.
- Registrar queues, review decisions, corrections, approval, or certificates.
- Authentication and session-lifecycle changes.
- Frontend wizard implementation.

## 3. Structured draft model

Every draft shall contain a `schemaVersion` and may contain these sections:

| Section | Required structure |
|---|---|
| Application metadata | Application type, jurisdiction, and selected registration office where available. |
| Bride | Legal name, date of birth, contact details, identity metadata, and address. |
| Groom | Legal name, date of birth, contact details, identity metadata, and address. |
| Marriage | Date, place, venue, category/type, and jurisdiction. |
| Witnesses | An ordered, configurable collection of witnesses with stable IDs, identity, contact, and address fields. |
| Draft progress | Current step, completed sections, schema version, and last-saved timestamp. |

The contract shall support Unicode names and addresses and shall not assume
English-only input. Identity metadata shall not require storage of evidence
binaries or introduce an unapproved government-identity integration.

## 4. User stories and acceptance criteria

### US-CAD-1 — Start a structured draft

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-1.1 | An authenticated citizen | They start a marriage application | The backend creates a citizen-owned DRAFT with a unique ID, application number, version, timestamps, schema version, and typed editable content. |
| CAD-1.2 | Initial structured values are supplied | The draft is created | Supplied values are validated and the canonical saved representation is returned. |
| CAD-1.3 | Unknown fields or server-owned fields are supplied | Creation is attempted | The request is rejected with a stable validation error and no partial draft is created. |

### US-CAD-2 — Save an incomplete draft

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-2.1 | A citizen owns a mutable draft | They save one or more form sections using the current version | Supplied structured values and draft progress are persisted atomically and the version increments. |
| CAD-2.2 | Later form sections are incomplete | The current step is saved | Missing later-step values do not prevent the draft save. |
| CAD-2.3 | A supplied value violates its field rule | A save is attempted | The save is rejected without modifying the stored draft, and errors identify stable field paths. |
| CAD-2.4 | A request attempts to change ID, owner, number, status, version, history, or server timestamps | A save is attempted | The request is rejected and server-owned values remain unchanged. |

### US-CAD-3 — Resume and list drafts

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-3.1 | A citizen previously saved a draft | They reload it | The complete canonical structured draft and progress are restored. |
| CAD-3.2 | A citizen lists their applications | Summaries are returned | Each summary contains only dashboard-relevant metadata, party display names where available, status, last update, and next action. |
| CAD-3.3 | A citizen requests another citizen's application | Authorization is evaluated | Access is denied without disclosing private draft content. |

### US-CAD-4 — Protect concurrent edits

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-4.1 | Two clients load the same draft version | The first client saves | Its update succeeds and advances the version. |
| CAD-4.2 | The second client saves with the stale version | The update is evaluated | HTTP 409 and a stable stale-version error are returned without overwriting the newer draft. |
| CAD-4.3 | An application is not in an editable state | A normal draft save is attempted | The update is rejected and persisted content remains unchanged. |

### US-CAD-5 — Validate supplied draft values

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-5.1 | Names, mobile numbers, dates, postal codes, or identity metadata are supplied | Validation runs | Documented format, character, and length constraints are applied consistently. |
| CAD-5.2 | A date of birth is in the future | A save is attempted | The relevant field is rejected. |
| CAD-5.3 | A marriage date precedes a party's date of birth | Both values are available | The inconsistent fields are rejected. |
| CAD-5.4 | Bride and groom resolve to the same available identity metadata | A save is attempted | The draft is rejected with a non-sensitive validation error. |
| CAD-5.5 | Witnesses are edited or removed | A save succeeds | Stable witness IDs preserve the identity of unaffected entries. |
| CAD-5.6 | Validation fails | The API responds | Each error contains a stable code, message, and field path such as `bride.dateOfBirth` or `witnesses[0].mobileNumber`. |

### US-CAD-6 — Evolve the draft schema safely

| AC ID | Given | When | Then |
|---|---|---|---|
| CAD-6.1 | A draft is saved | Persistence occurs | The payload records an explicit supported schema version. |
| CAD-6.2 | A supported older draft is read | The current service loads it | A deterministic compatibility mapping produces the current canonical response without losing recognized values. |
| CAD-6.3 | An unsupported schema version is encountered | The draft is read or updated | The operation fails with an explicit compatibility error and does not corrupt stored content. |

## 5. API and persistence requirements

- Create, retrieve, list, and update operations shall expose typed OpenAPI
  schemas for every nested object, enumeration, constraint, and error.
- Draft updates shall require the current version through `If-Match`.
- PostgreSQL remains authoritative. Structured editable content may remain in the
  existing JSONB payload, while ID, owner, number, status, version, and timestamps
  remain server-controlled relational columns.
- Serialization and deserialization shall use typed domain/request models rather
  than unrestricted maps.
- API responses shall return canonical server values after every successful save.

## 6. Compatibility and transition

The implementation design shall define how prototype payload keys such as
`brideName`, `groomName`, `brideDateOfBirth`, `groomDateOfBirth`, `marriageDate`,
`venue`, `address`, and `witnesses` map to the versioned structured draft. The
mapping shall be deterministic and covered by tests. Values that cannot be
mapped safely shall not be silently discarded.

Existing submission behavior is compatibility-only for this slice. A later
submission and validation capability shall define complete readiness rules.

## 7. Verification requirements

- Unit tests cover nested validation, field paths, mapping, and schema-version handling.
- PostgreSQL integration tests cover typed JSONB round trips and compatibility reads.
- API tests cover create, partial save, resume, summaries, ownership, unknown fields, and server-owned-field rejection.
- Concurrency tests cover conflicting manual saves and autosaves.
- Contract tests prove that generated OpenAPI schemas match the implemented request and response models.

## 8. Completion criteria

This capability is complete when a citizen can create, incrementally save, and
resume an incomplete typed draft without data loss; ownership, editability,
validation, and concurrency are enforced by the backend; compatibility behavior
is executable and documented; and all mapped tests pass against PostgreSQL.
