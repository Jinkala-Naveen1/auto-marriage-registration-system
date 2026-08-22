# Citizen Submitted Application Details Design

## Purpose

After a citizen submits or resubmits a marriage-registration application, the portal must let the application owner review the complete authoritative submission. The page shows every entered field, declarations, lifecycle status, and uploaded document. Documents support secure preview and download. The latest submitted version is the default, while earlier submissions remain available as read-only history.

This feature is a local-laptop demo. It does not add cloud hosting, legal certificate issuance, production identity integration, payment, or public access to private application data.

## User Experience

The citizen reaches `/citizen/applications/{applicationId}/details` from:

- a **View submitted application** action on submitted, correction-required, approved, and completed dashboard cards;
- the application status page; and
- the post-submission success state.

The page header contains the application number, current status, latest submission date, and a link back to status tracking. A version selector appears when the application has been submitted more than once. It defaults to the latest submission and labels older entries by submission number and date.

The read-only content is divided into accessible sections:

1. application metadata;
2. bride details, identity metadata, and address;
3. groom details, identity metadata, and address;
4. marriage details;
5. witnesses;
6. accepted declarations;
7. uploaded documents; and
8. submission-version history.

Empty optional values display **Not provided** rather than blank space. Dates and times use the citizen's locale. Raw enum values are translated into readable English or Telugu labels. Identity numbers are masked in the browser response except for the final four characters; the full stored value is not required for this review screen.

Each document card shows its evidence label, original filename, detected media type, size, evidence review status, and registrar note when present. Images open in an accessible in-page dialog. PDFs open in a new browser tab for preview. Every available file also has a download action. Unsupported preview types retain download access. Missing or unavailable content affects only its card, not the rest of the application page.

The page is read-only. Corrections continue through the dedicated correction workflow rather than editing from the details screen.

## Authoritative Submission Versions

The mutable application draft is not sufficient because it can change during correction. A new immutable submission snapshot is created in the same transaction as every successful submit or resubmit.

Create an `application_submission_snapshots` table containing:

- snapshot ID;
- application ID;
- monotonically increasing submission number per application;
- application version at submission;
- schema version;
- complete validated draft JSON;
- accepted declaration types;
- submitted-at timestamp; and
- submitting citizen ID for audit.

Create `application_submission_documents` rows that bind each snapshot to the exact document metadata and immutable storage object used for that submission. Each row stores the evidence type, original filename, detected media type, size, checksum, private storage reference, evidence status at submission, and version. Storage references never leave the backend.

Replacing a document for a correction creates a new storage object. Objects referenced by any submission snapshot are retained. Cleanup may delete only unreferenced objects. This guarantees that selecting an earlier submission displays and downloads the exact data submitted at that time.

Existing submitted applications without snapshots receive a one-time migration/backfill from their current validated draft, declarations, document metadata, and submission history timestamp. The backfill creates one snapshot and does not invent earlier versions.

## Backend API

### Submitted application details

`GET /api/applications/{applicationId}/submissions/latest`

Returns the latest submitted snapshot and a compact list of available submission versions.

`GET /api/applications/{applicationId}/submissions/{submissionNumber}`

Returns a selected immutable snapshot.

The response contains:

- application ID and number;
- current lifecycle status;
- selected submission number and submitted-at timestamp;
- masked, typed application draft fields;
- accepted declaration types;
- document metadata without storage references or checksums; and
- available versions containing only submission number and submitted-at timestamp.

Both endpoints require an authenticated `CITIZEN` who owns the application. A missing application, non-owner request, or nonexistent submission returns the same `404` response to prevent resource enumeration. Draft applications with no submission return `409 APPLICATION_NOT_SUBMITTED`.

### Snapshot document content

`GET /api/applications/{applicationId}/submissions/{submissionNumber}/documents/{type}?disposition=inline`

Streams owner-authorized content for preview. `disposition=attachment` downloads the same object. The response includes the validated media type, content length, safe content disposition, `Cache-Control: private, no-store`, and `X-Content-Type-Options: nosniff`.

Only `inline` and `attachment` are accepted. The backend derives the filename, media type, and storage reference from the snapshot; it never accepts them from the query string. Missing snapshot content returns `404` without exposing storage details.

The existing current-document endpoint remains available to the correction/upload workflow. Submitted-details UI uses only snapshot endpoints.

## Backend Components

- `SubmissionSnapshotRepository` persists and retrieves immutable snapshots and version summaries.
- `SubmissionSnapshotService` enforces ownership, selects latest or numbered versions, masks sensitive values, and maps the citizen response.
- `SubmissionSnapshotController` exposes JSON details and document streams.
- The submission transaction calls the repository only after readiness validation succeeds and before the application transition commits.
- `DocumentStorage` continues to open private MinIO objects. Snapshot retention prevents deletion of referenced objects.

Snapshot creation is idempotent for `(application_id, application_version)` and unique for `(application_id, submission_number)`. Retried submission requests return the existing snapshot rather than creating duplicates.

## Frontend Components and Data Flow

Extend `ApplicationService` with:

- `getLatestSubmission(applicationId, signal)`;
- `getSubmission(applicationId, submissionNumber, signal)`; and
- `getSubmissionDocument(applicationId, submissionNumber, type, disposition, signal)`.

`SubmittedApplicationDetailsPage` owns route-level loading, retry, not-found, unauthenticated, and not-submitted states. Focus moves to the page heading after navigation and to an error summary after a failed version change.

Focused presentation components render the summary, parties, marriage, witnesses, declarations, version selector, and document gallery. They receive display-ready data and do not call APIs directly.

Document preview uses an authenticated blob request rather than exposing a direct storage URL. The browser creates a temporary object URL, revokes it when the dialog closes or the page unmounts, and never stores document bytes in local storage or the query cache. Download creates a short-lived object URL with the server-provided safe filename and revokes it immediately after triggering the download.

React Query caches only submission JSON by application and submission number. Switching versions retains the existing screen until the new JSON arrives and clearly marks the loading state. Document blobs are not cached.

## Error Handling

- `401`: invoke the existing unauthenticated/session-expired flow.
- `404`: show **Application not found or unavailable** without revealing ownership information.
- `409 APPLICATION_NOT_SUBMITTED`: return the citizen to the draft workflow.
- Network or timeout failure: keep existing content visible and offer retry.
- Failed document preview/download: show a card-level error and retry action.
- Unsupported preview type: explain that preview is unavailable and retain download.
- A stale dashboard or status link never exposes data; backend authorization remains authoritative.

## Security and Privacy

- Every details and content request resolves the authenticated principal and verifies citizen ownership.
- Registrar access, if later required, uses a separate registrar contract rather than widening this citizen endpoint.
- Responses exclude owner IDs, storage references, checksums, OCR internals, and raw authentication data.
- Identity values are masked before serialization.
- Document headers prevent shared caching and MIME sniffing.
- Filenames pass the existing safe-filename policy before use in response headers.
- Application and document identifiers must not appear in analytics, client logs, or error text.
- Object URLs are short-lived and revoked.

## Accessibility and Responsive Behavior

Semantic headings and definition lists describe application fields. Submission history is a labeled control with a programmatic loading state. Document actions have evidence-specific accessible names. The preview dialog traps focus, supports Escape, restores focus to its opening button, and describes the selected document. Status is never communicated by color alone.

On small screens, sections and document actions stack vertically. Tables are avoided for party and witness fields so content does not require horizontal scrolling.

## Testing Strategy

Backend unit and integration tests prove:

- a successful submission creates exactly one immutable snapshot;
- an idempotent retry does not duplicate it;
- resubmission creates the next numbered snapshot;
- older snapshots retain their original details and document bytes;
- owner access succeeds while another citizen and anonymous requests receive non-enumerating responses;
- draft applications cannot use submitted-details endpoints;
- JSON excludes storage references, checksums, and unmasked identity values;
- inline and attachment responses have safe headers; and
- snapshot-referenced storage objects survive document replacement.

Frontend tests prove:

- every form section and optional-value fallback renders;
- the latest submission is selected by default;
- choosing an older version replaces all displayed values consistently;
- dashboard, status, and submission-success links navigate correctly;
- image preview, PDF preview, and download use authenticated blobs and revoke object URLs;
- document-level failures do not remove application details;
- session expiry and retry states use existing application behavior;
- English and Telugu labels resolve; and
- the page has no serious automated accessibility violations.

A local end-to-end test submits an application with PDF and image fixtures, opens the details page, compares representative displayed values with the submitted input, previews the image and PDF, downloads both, performs a correction/resubmission, and verifies both immutable versions.

## Acceptance Criteria

1. An application owner can open a complete read-only view after submit or resubmit.
2. The latest submission is authoritative and earlier submission versions remain selectable.
3. All entered application, bride, groom, marriage, witness, and declaration data is displayed.
4. Every submitted document exposes metadata plus owner-only preview and download when content is available.
5. Images and PDFs preview without revealing MinIO or internal storage references.
6. Another citizen cannot discover application or document content.
7. Replacing documents or resubmitting cannot change earlier snapshot content.
8. The flow works locally in English and Telugu on mobile and desktop layouts.
