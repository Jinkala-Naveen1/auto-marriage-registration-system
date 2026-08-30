# Local Document OCR Design

**Status:** Approved in chat; pending written-spec review  
**Date:** 2026-08-30  
**Scope:** Demo-only English OCR for locally stored identity documents and wedding invitations

## Goal

Add a secure, local OCR workflow that accepts PNG, JPEG, and PDF documents, extracts structured marriage-registration data, and requires a citizen to review and confirm every value before the application draft changes.

The workflow supports bride and groom identity documents, witness identity documents, and a wedding invitation. It is a demo capability, not identity verification. OCR output is advisory and never authoritative without confirmation.

## Non-goals

- Production object storage, cloud OCR, or external identity verification
- Authenticating Aadhaar documents or validating Aadhaar numbers
- Hindi, Telugu, handwriting, or arbitrary document-layout support
- Automatic application updates from unreviewed OCR output
- Malware scanning beyond strict content validation required for this local demo
- Registrar-side OCR review or legal certificate issuance

## Supported documents

| Document kind | Extracted fields |
|---|---|
| `BRIDE_IDENTITY` | name, date of birth, gender, address, document identifier |
| `GROOM_IDENTITY` | name, date of birth, gender, address, document identifier |
| `WITNESS_IDENTITY` | name, date of birth, gender, address, document identifier; associated with a stable witness ID |
| `WEDDING_CARD` | bride name, groom name, wedding date, wedding time, venue, place |

The initial automated accuracy baseline is the six synthetic fixtures under `docs/test/fixtures/ocr`. Identity fixtures are explicitly marked `DEMO — NOT VALID` and are not replicas of government documents.

## Architecture

### Upload and local storage

Spring MVC accepts `multipart/form-data` on an authenticated citizen endpoint scoped to an owned application. The request contains the document kind, optional witness ID, and one file.

The upload boundary:

- accepts PNG, JPEG, and PDF based on decoded content, not filename alone;
- applies configurable file-size and PDF-page limits;
- rejects empty, malformed, encrypted, or unsupported documents;
- strips the original path and stores bytes under an application-scoped generated identifier;
- keeps the original filename only as sanitized display metadata;
- stores files beneath a configured root and verifies every resolved path remains inside that root;
- exposes only an opaque document reference through APIs.

Local storage is mounted as a named Compose volume. Test storage uses a temporary directory and is removed by the test lifecycle.

### OCR engine

The backend invokes the locally installed Tesseract command-line program through a narrow `OcrEngine` interface. The Docker image installs Tesseract and English language data. Process execution uses an argument list rather than a shell, has a fixed timeout, captures bounded output, and treats non-zero exit, timeout, or missing executable as stable OCR errors.

PNG and JPEG inputs are decoded and normalized before OCR. PDFBox renders each accepted PDF page at a fixed OCR-appropriate resolution. Tesseract processes each page independently and the engine combines page text in order. Temporary rendered images are created below a managed working directory and deleted in a `finally` path.

The engine returns raw text plus engine confidence when available. Application code does not depend directly on Tesseract-specific types.

### Parsing and normalization

Document-specific parsers convert OCR text into candidate fields. Parsers are deterministic Java components with no database or filesystem access.

Normalization includes:

- trimming and collapsing whitespace;
- ISO date conversion after accepting the fixture's English long-date format and common numeric forms;
- closed gender values where recognized;
- preserving a human-readable normalized address;
- retaining raw candidate text for review;
- never inventing a missing value.

Each extracted field contains its normalized value, source text, confidence, and status: `RECOGNIZED`, `UNCERTAIN`, `MISSING`, or `CONFLICTING`.

Confidence is advisory. A high confidence value never bypasses citizen confirmation. Missing required fields, failed normalization, or low confidence produce warnings rather than fabricated data.

### Extraction persistence

A PostgreSQL `ocr_extractions` record stores:

- extraction ID and application owner context;
- opaque local document reference and sanitized original filename;
- document kind and optional witness ID;
- raw OCR text;
- structured candidate JSON;
- extraction status and timestamps;
- engine/parser version labels for reproducibility.

The record does not store filesystem paths exposed to clients. An extraction is immutable after processing. Confirmation creates a separate audit record containing the reviewed values and the application version used for the write.

### API

`POST /api/applications/{applicationId}/ocr-extractions`

- Authenticated citizen and owned application required.
- Multipart fields: `documentKind`, optional `witnessId`, and `file`.
- Synchronously stores, renders if required, runs OCR, parses fields, and returns `201` with the extraction.
- This endpoint never updates the application draft.

`GET /api/applications/{applicationId}/ocr-extractions/{extractionId}`

- Returns the persisted extraction to its owning citizen.
- Does not return a local path or raw document bytes.

`POST /api/applications/{applicationId}/ocr-extractions/{extractionId}/confirm`

- Accepts the complete reviewed field set and quoted expected application version.
- Rejects unknown fields, missing required values, an unrelated extraction, an invalid witness association, or stale application versions.
- Applies only fields owned by that document kind.
- Returns the authoritative updated application response.
- Repeating confirmation for an already confirmed extraction returns the original result without applying a second write.

The OpenAPI contract documents multipart fields, extraction candidates, warnings, confirmation requests, and stable errors.

## Draft mapping

- Bride identity confirmation updates bride legal name, date of birth, gender, and the shared/application address only when those fields are explicitly present in the reviewed request.
- Groom identity confirmation updates groom legal name, date of birth, gender, and the shared/application address under the same rule.
- Witness identity confirmation updates the witness selected by stable witness ID. It never selects a witness by list index.
- Wedding-card confirmation updates bride and groom names plus marriage date, time, venue, and place.

Because the current draft model may not expose every extracted field, the implementation will first reconcile parser output with the exact existing draft schema. Extracted fields with no approved draft destination remain visible in the extraction result but are not silently stored in unrelated fields.

## Cross-document checks

When related confirmed or candidate extractions exist, the service compares normalized names:

- wedding-card bride versus bride identity;
- wedding-card groom versus groom identity;
- witness identity name versus the selected draft witness.

Comparison ignores case and repeated whitespace only. A mismatch is `CONFLICTING` and must be corrected or explicitly confirmed by the citizen. The system does not use fuzzy matching to silently accept different names.

## Failure handling

Stable error codes cover:

- unsupported media type;
- invalid or encrypted PDF;
- excessive upload size or page count;
- unsafe storage resolution;
- OCR timeout, unavailable engine, and engine failure;
- extraction not found or not owned;
- invalid document/witness association;
- invalid reviewed fields;
- stale application version.

Failures do not expose command output, local paths, document contents, or exception internals. If OCR fails after storage, the extraction is recorded as failed and the document remains available for a controlled retry; incomplete temporary render files are deleted.

## Accuracy and user review

OCR cannot be guaranteed error-free. Correctness is enforced by workflow rather than by claiming perfect recognition:

1. Every candidate field is displayed beside the uploaded document in the future wizard UI.
2. Uncertain, missing, and conflicting values are highlighted.
3. The citizen can correct every value.
4. No draft mutation occurs until explicit confirmation.
5. Backend validation and optimistic locking run again at confirmation.

The citizen application wizard is not implemented on the current branch. This delivery implements the backend upload, extraction, persistence, confirmation contract, and executable API tests. The wizard delivery will consume the contract and provide the visual review screen; it must not bypass confirmation.

## Testing

### Unit tests

- Each parser extracts the exact expected values from representative raw OCR text.
- Normalization covers supported date formats, whitespace, missing fields, and invalid values.
- Cross-document checks identify exact matches and conflicts.
- Storage rejects traversal and keeps resolved files within its configured root.
- Process runner covers success, timeout, non-zero exit, and bounded diagnostics using a fake process boundary.

### Integration tests

- Upload each of the six PNG fixtures and assert the expected structured fields.
- Wrap representative fixtures into PDFs and assert equivalent extraction.
- Cover multipage, malformed, encrypted, oversized, and excessive-page PDFs.
- Verify authentication, ownership isolation, CSRF behavior, opaque references, and absence of local paths.
- Confirm reviewed fields and assert the authoritative draft and version.
- Prove stale confirmation fails and duplicate confirmation is idempotent.
- Verify extraction records survive a Spring context restart against PostgreSQL.

Exact OCR-engine assertions run in the Docker/integration profile where Tesseract is installed. Fast Maven tests use a deterministic fake `OcrEngine`, so normal unit tests do not depend on a host Tesseract installation.

## Deployment and configuration

Configuration includes:

- local storage root;
- maximum upload bytes;
- maximum PDF pages;
- OCR process timeout;
- Tesseract executable path;
- OCR language fixed to `eng` for this scope.

Compose installs Tesseract in the backend image and mounts a local named volume for documents. Production profiles may disable this demo capability explicitly. Startup validation fails clearly when OCR is enabled but the configured storage root is unusable; engine availability is reported through the OCR operation without breaking unrelated API startup.

## Security and privacy

- Only the owning authenticated citizen can upload, read, or confirm an extraction.
- CSRF protections apply to browser upload and confirmation.
- Registrar and public endpoints cannot retrieve OCR data or source documents.
- Logs contain correlation and extraction IDs, never raw OCR text or document bytes.
- Responses never reveal local filesystem paths or Tesseract command diagnostics.
- Local files are demo data and must not be treated as verified identity evidence.

## Delivery boundary

This capability is complete when the backend can safely store the supported formats locally, extract and persist English candidate data, return reviewable results, and apply only explicitly confirmed values with optimistic concurrency. Visual review in the citizen wizard is a dependent frontend task, not part of this backend slice.
