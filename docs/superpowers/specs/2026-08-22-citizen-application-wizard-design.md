# Citizen Application Wizard Design

**Date:** 2026-08-22  
**Status:** Approved in chat; pending written-spec review  
**Scope:** Citizen workflow stages 1–5

## Goal

Replace the protected `/citizen/applications/new` coming-soon page with a usable,
accessible, English/Telugu citizen workflow that creates, saves, resumes, completes,
and submits a marriage-registration application through the existing backend APIs.

## Scope

The first delivery includes:

1. application details;
2. bride details;
3. groom details;
4. marriage details;
5. witnesses;
6. metadata-only evidence, declarations, review, and submission;
7. save-and-continue and resume from the dashboard;
8. client validation, backend validation, optimistic-version conflicts, retry states,
   accessibility, localization, and automated tests.

Correction/resubmission screens, detailed lifecycle history, certificate display, and
public verification UI remain outside this slice. The backend APIs for those later
capabilities remain unchanged.

## Safety Boundary

Evidence remains workflow simulation only. The browser does not upload or read file
content. Citizens enter or select a filename solely as metadata. Every evidence screen
must state: “Demo only—no file is uploaded.” The frontend must not accept base64, paths,
URLs, caller-selected storage references, or binary content. The backend continues to
generate the opaque evidence reference.

## User Experience

The wizard uses a responsive route-based stepper:

| Step | Route suffix | Purpose |
|---|---|---|
| Application | `application` | Application type, jurisdiction, registration office |
| Bride | `bride` | Legal name, birth date, mobile, identity metadata, address |
| Groom | `groom` | Legal name, birth date, mobile, identity metadata, address |
| Marriage | `marriage` | Date, place, venue, category, jurisdiction |
| Witnesses | `witnesses` | At least two witnesses with identity/contact/address metadata |
| Review | `review` | Six evidence metadata entries, both declarations, summary, submit |

Starting a new application creates a version-1 draft, then navigates to its canonical
route: `/citizen/applications/{applicationId}/edit/{step}`. Dashboard draft and
correction-required cards link to the canonical route rather than creating duplicates.
Direct navigation reloads the draft from the backend.

Each data-entry step has Previous and Save and continue actions. Save validates the
current step locally, merges it into the complete typed draft, updates `progress`, and
sends the current quoted version through `If-Match`. A successful response replaces the
local draft/version and advances to the next route. The review step saves any remaining
draft changes before evidence operations.

## Frontend Architecture

### Service boundary

Extend `Services` with an `applications` service exposing stable frontend models:

- `createDraft(initialDraft, signal)`
- `getDraft(applicationId, signal)`
- `updateDraft(applicationId, version, draft, signal)`
- `provideEvidence(applicationId, type, filename, expectedVersion, signal)`
- `listEvidence(applicationId, signal)`
- `acceptDeclarations(applicationId, signal)`
- `submit(applicationId, version, idempotencyKey, signal)`

The backend adapter owns generated OpenAPI request shapes, headers, cookie/CSRF behavior,
and conversion to the stable frontend model. Components never import generated schemas.

### Feature modules

Create `frontend/src/features/applications/` with:

- route/container orchestration;
- a responsive stepper layout;
- one focused form component and schema per step;
- immutable draft merge/progress helpers;
- evidence/declaration review components;
- loading, conflict, validation-summary, and submission states.

Use React Hook Form and Zod, following the authentication form patterns. TanStack Query
owns server state, mutation state, invalidation, and retries. Form values remain local to
the active step; the authoritative saved state is always the backend draft response.

### Routes

- `/citizen/applications/new` creates a draft once and redirects to its canonical route.
- `/citizen/applications/:applicationId/edit/:step` loads and edits the draft.
- Unknown steps redirect to the saved `currentStep`.
- Anonymous users continue to pass through `ProtectedRoute`.

## Validation

Frontend schemas mirror the current backend contract without inventing stricter legal
rules. Required submission fields include bride and groom legal names and birth dates,
marriage date/place/venue, and at least two named witnesses. Mobile, length, date, and
identity/address constraints match the generated OpenAPI contract and backend validation.

Step validation prevents advancing but does not claim the whole application is ready.
The final review renders backend `SUBMISSION_NOT_READY` field violations as an accessible
summary with links to the relevant step. Backend errors remain authoritative.

## Evidence and Declarations

The review step displays exactly six closed evidence types:

- bride identity;
- groom identity;
- bride age proof;
- groom age proof;
- address proof;
- marriage evidence.

Each entry accepts a safe display filename and tracks its independent optimistic evidence
version. Replacement uses the returned version. Both required declarations must be checked
together before the declaration request is sent. The final submit button is enabled only
when the draft steps are locally complete, all six evidence entries exist, and both
declarations have been confirmed.

## Error and Concurrency Handling

- Authentication expiry returns the user to login through the existing session boundary.
- Network/server errors retain entered form values and show localized retry feedback.
- `STALE_APPLICATION_VERSION` reloads the authoritative draft, explains that another save
  won, and requires the citizen to review before resaving.
- `STALE_EVIDENCE_VERSION` reloads the evidence checklist.
- `SUBMISSION_NOT_READY` shows the backend field violations without discarding progress.
- Unknown or forbidden applications use a non-disclosing not-found presentation.
- Submit uses a generated idempotency key retained for retries of the same attempt.

## Localization and Accessibility

All labels, instructions, validation errors, evidence names, declaration copy, status
messages, and actions are available in English and Telugu. The stepper exposes the current
step semantically, every control has a programmatic label, validation summaries receive
focus, pending actions prevent duplicate submission, and status is never conveyed by color
alone. Mobile layouts use one column with touch-sized actions; desktop layouts may group
related fields without changing reading order.

## Testing

Development follows test-driven development:

- unit tests for draft merge/progress helpers and all validation schemas;
- component tests for every step, keyboard behavior, localized errors, pending state, and
  backend-error recovery;
- service adapter tests for paths, bodies, `If-Match`, idempotency, CSRF integration, and
  error normalization;
- router tests for create redirect, direct resume, protected access, and unknown steps;
- dashboard tests for Continue application links;
- accessibility checks for the wizard and review page;
- deterministic Playwright journey for create, save, resume, evidence, declarations, and
  submit;
- live Playwright journey against Spring/PostgreSQL for the same primary flow.

Full acceptance requires frontend tests, typecheck, lint, production build, deterministic
and live Playwright coverage, the complete backend Maven suite, Compose validation, and a
clean diff check.

## Non-goals

- Actual binary uploads or object storage
- OCR or automated evidence validation
- Correction/resubmission UI
- Detailed history UI
- Certificate and public verification UI
- Payments, government integrations, signing, or legal issuance
- Registrar or administration frontend experiences
