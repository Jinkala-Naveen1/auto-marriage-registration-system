# DEV-007 context — Document evidence workflow

Status: complete after full verification.

DEV-007 adds a closed six-item evidence checklist and two citizen declarations. It persists only
validated original filenames, backend-generated opaque references, workflow status, registrar notes,
versions, and timestamps. Citizen mutation is limited to DRAFT or CORRECTION_REQUESTED; registrar
review is limited to SUBMITTED. Correction invalidates declarations and approval requires all six
current items to be ACCEPTED.

The capability deliberately excludes binary upload/storage, paths, URLs, OCR, identity verification,
digital signing, and legal issuance. Those remain tracked by GAP-005, GAP-006, and GAP-007.
