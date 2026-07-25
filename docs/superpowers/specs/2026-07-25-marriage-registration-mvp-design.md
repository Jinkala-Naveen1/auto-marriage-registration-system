# Auto Marriage Registration MVP Design

## Purpose

Build a locally runnable, end-to-end prototype that demonstrates a citizen submitting a marriage-registration application and a registrar reviewing, correcting, approving, or rejecting it from the same Flutter mobile application.

The system generates only a draft certificate record. Legal issuance, government identity verification, digital signatures, payments, and external notifications remain future integrations.

## Scope

### Citizen experience

- Sign in with a mobile number and the development OTP `123456`.
- Create and edit a draft application.
- Enter bride, groom, marriage, and witness details.
- Attach supporting document metadata and locally upload files through the backend.
- Submit the completed application.
- View status history and registrar correction requests.
- Resubmit after corrections.
- View approved draft-certificate details.

### Registrar experience

- Sign in with the seeded registrar mobile number `9000000000` and OTP `123456`.
- View submitted applications.
- Inspect application details and uploaded-document metadata.
- Request corrections with a reason.
- Approve or reject an application with an audit entry.
- View draft-certificate details created after approval.

## Architecture

The repository contains three primary units:

- `mobile-app`: Flutter application with role-based navigation, Riverpod state management, Dio HTTP access, and feature-oriented modules.
- `backend`: Java 21 Spring Boot modular monolith exposing REST APIs, persisting workflow data with Spring Data JPA, and validating status transitions.
- `infrastructure`: Docker Compose configuration for PostgreSQL and the backend, plus local storage volumes.

The backend owns all workflow decisions. The mobile application never accesses PostgreSQL or storage directly.

## Authentication

The MVP uses a development OTP provider that accepts `123456`. A successful verification returns a bearer token representing the user and role.

- New mobile numbers become `CITIZEN` users.
- The seeded mobile number `9000000000` is a `REGISTRAR`.
- Tokens are opaque random values stored server-side for the prototype.
- Production authentication is outside this MVP, but the OTP provider and token service are isolated behind interfaces.

## Domain Model

- `User`: ID, mobile number, role, and created timestamp.
- `MarriageApplication`: ID, public number, citizen, bride/groom details, marriage details, address, status, and timestamps.
- `Witness`: application, name, mobile number, and address.
- `SupportingDocument`: application, type, original filename, content type, storage key, size, and upload timestamp.
- `StatusHistory`: previous/new status, comment, acting user, and timestamp.
- `DraftCertificate`: application, certificate number, verification code, and generated timestamp.

## Workflow

Allowed transitions are:

- `DRAFT` to `SUBMITTED` by the owning citizen.
- `SUBMITTED` to `CORRECTION_REQUESTED`, `APPROVED`, or `REJECTED` by a registrar.
- `CORRECTION_REQUESTED` to `SUBMITTED` by the owning citizen.

Approval creates one immutable draft-certificate record. Repeated approval attempts are rejected.

## API

All protected endpoints use `Authorization: Bearer <token>`.

- `POST /api/auth/request-otp`
- `POST /api/auth/verify-otp`
- `GET /api/me`
- `POST /api/applications`
- `GET /api/applications/mine`
- `GET /api/applications/{id}`
- `PUT /api/applications/{id}`
- `POST /api/applications/{id}/documents`
- `POST /api/applications/{id}/submit`
- `GET /api/registrar/applications`
- `POST /api/registrar/applications/{id}/request-correction`
- `POST /api/registrar/applications/{id}/approve`
- `POST /api/registrar/applications/{id}/reject`
- `GET /api/applications/{id}/certificate`
- `GET /api/certificates/verify/{verificationCode}`

## Validation and Error Handling

- Mobile numbers contain exactly 10 digits.
- Names and venue are nonblank.
- Bride and groom must each be at least 18 on the marriage date for this prototype.
- At least two witnesses and `BRIDE_ID`, `GROOM_ID`, `WITNESS_ID`, and `MARRIAGE_PHOTO` documents are required for submission.
- Correction and rejection reasons are mandatory.
- Responses use 401 for unauthenticated, 403 for forbidden, 404 for missing, 400 for validation, and 409 for invalid transitions.
- Errors use a stable JSON envelope with `code`, `message`, and field errors.

## Storage and Security Boundaries

- PostgreSQL stores structured data and file references.
- Development uploads use a configurable local directory.
- Generated storage keys replace submitted filenames; path traversal is rejected.
- Files are limited to 10 MB and JPEG, PNG, or PDF.
- Aadhaar eKYC, biometrics, AI decisions, digital signatures, payments, and production SMS are excluded.
- No unmasked Aadhaar number is stored as a structured field.

## User Interface

The Material 3 Flutter app supports Android-first responsive layouts:

- Authentication
- Citizen dashboard and status cards
- Multi-section application form
- Document checklist
- Review and submission
- Timeline and correction details
- Registrar work queue
- Registrar review and decisions
- Draft-certificate details and verification

English is the MVP language; localization structure remains for later Telugu and Urdu support.

## Testing

- Backend unit tests cover age, submission requirements, ownership, authorization, and transitions.
- Backend integration tests cover authentication through public certificate verification.
- Flutter unit tests cover DTO parsing and state behavior.
- Flutter widget tests cover role routing, validation, and role dashboards.
- A smoke-test script exercises the end-to-end API workflow against Docker.

## Local Operation

- `docker compose up --build` starts PostgreSQL and the backend.
- Flutter uses `flutter run` with a backend base URL passed through `--dart-define`.
- Seed data creates only the registrar account.
- README documentation covers prerequisites, credentials, commands, workflow, and limitations.

## Completion Criteria

- Backend and Flutter tests pass.
- Docker services become healthy.
- The smoke test completes login, draft creation, submission, correction, resubmission, approval, and public verification.
- The Flutter app performs the same workflow.
- No secrets or generated build outputs enter Git.
