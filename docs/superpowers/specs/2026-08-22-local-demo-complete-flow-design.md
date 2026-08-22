# Local Demo Complete Application Flow Design

**Date:** 2026-08-22  
**Status:** Approved in chat; pending written-spec review  
**Scope:** Local laptop demo from citizen application through registrar decision and certificate verification

## Goal

Deliver a cloud-independent demonstration in which a citizen uploads real documents,
receives local OCR suggestions, submits an application, responds to registrar corrections,
and downloads a demonstrably non-legal certificate after approval. A minimal registrar UI
must make the entire workflow operable and testable without manual API calls.

## Demo Boundary

The system is a local prototype, not a government or legally valid registration service.
It uses local development OTP, contains no government identity integration, performs no
digital signing, and issues no legally valid certificate. Every generated certificate and
verification response must state **DEMO — NOT LEGALLY VALID**. No cloud service is needed.

## Runtime Architecture

Docker Compose runs:

- React/Vite frontend;
- Spring Boot backend;
- PostgreSQL for authoritative workflow metadata;
- MinIO for S3-compatible local document object storage;
- a local OCR service using Tesseract, with PDF pages rendered to images before OCR.

Spring Boot owns authorization, workflow transitions, upload policy, object keys, OCR job
state, correction scope, certificate generation, and public verification. The browser
never receives storage credentials or selects object keys. Automated tests replace the
real OCR adapter with a deterministic adapter; a separate smoke test exercises Tesseract.

## Application Lifecycle

The supported lifecycle is:

```text
DRAFT -> SUBMITTED -> CORRECTION_REQUESTED -> SUBMITTED -> APPROVED
```

A registrar may request multiple correction cycles. Approval creates one immutable demo
certificate for the approved application version. Existing optimistic versions and
idempotency rules continue to protect draft saves and submission. Registrar decisions use
their own expected application version and idempotency key.

## Status and History

The citizen application detail API returns a privacy-safe ordered timeline derived from
persisted lifecycle history. Each event contains a public event type, display timestamp,
actor category, and citizen-safe explanation. It never exposes internal user IDs, raw
exception messages, object keys, OCR internals, or registrar-only notes.

Citizen routes include:

- `/citizen/applications/:id/status`
- `/citizen/applications/:id/corrections`
- `/citizen/applications/:id/certificate`

The dashboard links each application to its correct next action. Successful submission
shows a confirmation containing the application number before the citizen continues to
the status page.

## Secure Document Uploads

Evidence changes from filename-only metadata to binary-backed documents while retaining
the six closed evidence types. Upload requests use multipart form data and require the
current evidence version. The backend enforces:

- authenticated ownership and editable application state;
- configured maximum size;
- JPG, PNG, and PDF allowlists;
- filename normalization and MIME signature verification;
- generated opaque object keys;
- streaming storage without base64 or whole-file browser persistence;
- replacement and pre-submission deletion with optimistic concurrency;
- no object key, filesystem path, or storage credential in public responses.

MinIO buckets are private. Downloads and previews stream through authorized backend
endpoints. Object replacement is coordinated so database metadata never points to a
missing object; abandoned objects are removed by compensating cleanup. Malware scanning
is represented by a provider interface and a local demo scanner that rejects the EICAR
test signature. Production malware assurance remains outside the demo boundary.

Evidence states are `SELECTED` (frontend only), `UPLOADING`, `UPLOADED`, `PROCESSING`,
`OCR_COMPLETE`, `OCR_FAILED`, and `CORRECTION_REQUIRED`. Stored metadata records checksum,
detected media type, size, original display filename, storage reference, OCR state,
versions, and timestamps.

## OCR

After a successful upload, the backend creates a durable OCR job. A worker claims pending
jobs, downloads the object from MinIO, invokes the OCR adapter, and stores normalized text,
field suggestions, confidence, page count, and failure category. Retries are bounded and
idempotent. OCR failure does not discard the document or automatically block human review.

The frontend displays extracted suggestions separately from citizen-entered data. The
citizen must explicitly choose a suggestion before it changes a draft field. Registrar
screens show the original document, citizen value, OCR suggestion, confidence band, and
review status without claiming artificial certainty.

## Correction and Resubmission

A registrar correction request contains at least one structured item. Each item identifies
an allowed draft field or evidence type, a citizen-safe reason, and whether replacement is
required. The backend validates correction paths against a closed allowlist and stores the
request atomically with the lifecycle transition.

While `CORRECTION_REQUESTED`, only listed draft fields and evidence types are editable.
The correction page groups exact issues, registrar reasons, existing values, and actions.
Resubmission is blocked until every correction item is resolved, required evidence exists,
and declarations are accepted again for the corrected application/evidence versions.
Resubmission uses the existing idempotent submission boundary and adds a history event.

## Registrar Demo Workflow

Registrar routes include:

- `/registrar/dashboard`
- `/registrar/applications`
- `/registrar/applications/:id`

The queue supports status filtering and opens a review workspace containing application
sections, documents, OCR results, evidence review state, and public-safe history. The
registrar can accept evidence, request structured correction, or approve when backend
readiness rules pass. Correction and approval require confirmation dialogs, expected
versions, idempotency keys, and localized success/error feedback. Reject remains outside
this delivery unless already supported safely by the lifecycle.

## Demo Certificate and Verification

Approval generates a PDF on the backend from approved canonical data. The PDF includes the
application/certificate number, parties, marriage details, generation timestamp, public
verification code, QR code for the local verification URL, and a prominent repeated
**DEMO — NOT LEGALLY VALID** watermark. The PDF is stored privately in MinIO with a checksum.

The owning citizen can view certificate metadata and download the PDF through an
authenticated streaming endpoint. `/verify-certificate/:verificationCode` is public and
returns only certificate number, limited marriage metadata, issue timestamp, verification
status, and the demo disclaimer. It never returns source documents, addresses, identity
metadata, mobile numbers, OCR text, or internal IDs.

## Error Handling and Recovery

- Upload interruption retains the selected-file UI state and offers an explicit retry.
- Unsupported, oversized, signature-mismatched, or malware-test files receive stable,
  localized error codes.
- Stale evidence/application versions reload authoritative state without overwriting it.
- OCR retries are bounded; exhausted jobs become `OCR_FAILED` and remain reviewable.
- Object-store unavailability produces retryable service errors and no partial metadata.
- Correction and approval reject duplicate or stale legal actions safely.
- Certificate generation failure leaves the application approved with a visible
  `GENERATION_FAILED` certificate state that can be retried idempotently by a registrar.
- Session expiry always returns users through the existing authentication boundary.

## Security and Privacy

All citizen and registrar APIs enforce role and ownership. Upload/download endpoints use
streaming, private objects, secure response headers, safe filenames, and correlation IDs.
Logs and frontend telemetry exclude document contents, OCR text, OTPs, identity values,
mobile numbers, addresses, object keys, and signed URLs. Public verification is deliberately
minimal and rate limited. Local Compose secrets are development-only and documented as such.

## Testing and Acceptance

Backend tests cover upload policy, MIME detection, object compensation, ownership,
optimistic replacement, OCR state transitions, correction allowlists, resubmission gates,
registrar decisions, PDF generation, and public-verification privacy. PostgreSQL/MinIO
integration tests prove binary round trips, replacement, deletion, restart durability, and
private access. A deterministic OCR adapter drives repeatable tests; real Tesseract has a
separate fixture smoke test.

Frontend tests cover status timelines, upload progress/failure/retry, OCR suggestion
confirmation, correction scoping, registrar queue/review/confirmation, certificate
download, public verification, English/Telugu copy, keyboard behavior, responsive layouts,
and accessibility.

Playwright must prove three live Compose journeys:

1. citizen uploads and submits, registrar approves, citizen downloads the demo PDF, and
   public verification succeeds;
2. registrar requests document and field corrections, citizen resolves and resubmits,
   registrar approves, and the timeline records both cycles;
3. upload, OCR, stale-version, and recoverable network failures show actionable recovery.

Final acceptance requires generated OpenAPI consistency, frontend typecheck/lint/unit/build,
deterministic browser tests, backend Maven tests, Compose validation, MinIO integration,
the Tesseract smoke fixture, all live journeys, PDF content assertions, accessibility
checks, and a clean repository diff.

## Delivery Decomposition

Implementation proceeds as independently reviewable slices:

1. lifecycle/status contracts and citizen timeline;
2. MinIO binary evidence storage and upload APIs;
3. durable OCR jobs, Tesseract adapter, and citizen suggestions;
4. structured correction/resubmission backend and citizen UI;
5. registrar queue, review, evidence decisions, correction, and approval UI;
6. demo PDF certificate, download, and public verification UI;
7. complete local Compose orchestration and end-to-end verification.

