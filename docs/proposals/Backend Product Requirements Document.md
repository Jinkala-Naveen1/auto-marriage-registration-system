# Backend Product Requirements Document
## Auto Marriage Certificate Generation Platform

**Product:** Auto Marriage Certificate Generation Platform  
**Component:** Backend  
**Version:** 1.0  
**Technology:** Java 21 + Spring Boot + PostgreSQL  
**Architecture:** Modular Monolith  
**Initial Geography:** Telangana  
**Initial Throughput:** 100–200 applications/day  
**Primary Consumer:** Responsive Web Application  
**Future Consumers:** Flutter Android/iOS application, government integrations

---

# 1. Objective

Build a secure backend platform that manages the complete digital marriage-registration lifecycle from citizen application creation through document submission, validation, registrar review, corrections, approval, and certificate generation.

The backend will automate administrative processing but will not autonomously issue a legally valid marriage certificate.

Final approval must remain an explicit action performed by an authorized registrar.

---

# 2. Backend Responsibilities

The backend shall provide:

1. User authentication
2. Role-based authorization
3. Marriage application management
4. Bride and groom data management
5. Marriage details
6. Witness management
7. Secure document management
8. Configurable evidence requirements
9. OCR orchestration
10. Validation engine
11. Application workflow
12. Registrar review
13. Correction workflow
14. Approval/rejection
15. Certificate generation
16. QR verification
17. Notifications
18. Audit logging
19. Administration/configuration
20. Operational monitoring

---

# 3. Roles

Support the following roles:

### CITIZEN

May:

- Manage own applications
- Upload own documents
- Submit applications
- Respond to corrections
- View application status
- Download approved certificate

### REGISTRAR

May:

- Access applications assigned to permitted offices
- Review documents
- Add review comments
- Request corrections
- Approve
- Reject
- Initiate certificate generation/signing

### GOVERNMENT_ADMIN

May:

- Configure offices
- Manage officials
- Configure validation requirements
- Configure evidence types
- Configure certificate templates
- Access operational reporting

### AUDITOR

Read-only access to authorized audit information.

### SYSTEM

Used for internal asynchronous/system-generated actions.

---

# 4. Architecture

Use a modular monolith for V1.

Modules:

```text
auth
user
office
marriage-application
person
marriage-details
witness
document
ocr
validation
workflow
registrar
correction
certificate
notification
audit
configuration
```

Modules must expose clear interfaces and must not directly depend on another module's database internals.

---

# 5. Core Aggregate

The primary domain aggregate is:

`MarriageApplication`

An application contains:

```text
applicationId
applicationNumber
citizenId
registrationOfficeId
status
applicableRegistrationType
bride
groom
marriageDetails
witnesses
documents
validationResults
correctionRequests
registrarDecisions
certificate
createdAt
updatedAt
submittedAt
```

---

# 6. Application Lifecycle

Implement an explicit state machine.

```text
DRAFT
  ↓
IN_PROGRESS
  ↓
READY_FOR_REVIEW
  ↓
SUBMITTED
  ↓
UNDER_REVIEW
  ├──→ CORRECTION_REQUIRED
  │          ↓
  │    CORRECTION_SUBMITTED
  │          ↓
  │    UNDER_REVIEW
  │
  ├──→ REJECTED
  │
  └──→ APPROVED
             ↓
      CERTIFICATE_GENERATED
             ↓
      SIGNATURE_PENDING
             ↓
      COMPLETED
```

Every status transition must:

- Be authorized
- Be validated
- Be timestamped
- Record actor
- Produce an audit event

Invalid transitions must return an explicit domain error.

---

# 7. Authentication

V1 citizen authentication:

- Mobile number
- OTP
- Access token
- Refresh token

Official authentication must be isolated so government SSO can replace the initial mechanism later.

Requirements:

- OTP expiry
- Rate limiting
- Maximum retry count
- Token rotation
- Session revocation
- Account lock protection
- Audit authentication failures

Never expose OTP values in application logs.

---

# 8. Authorization

Implement RBAC.

Permissions must distinguish actions such as:

```text
APPLICATION_CREATE
APPLICATION_READ_OWN
APPLICATION_UPDATE_OWN
APPLICATION_SUBMIT

APPLICATION_REVIEW
APPLICATION_REQUEST_CORRECTION
APPLICATION_APPROVE
APPLICATION_REJECT

CERTIFICATE_GENERATE
CERTIFICATE_SIGN

OFFICE_MANAGE
USER_MANAGE
CONFIGURATION_MANAGE
AUDIT_READ
```

Authorization must be enforced by the backend, not merely hidden in the frontend.

---

# 9. Marriage Application

Citizen shall be able to:

- Create draft
- Save partially completed draft
- Resume draft
- Update permitted fields
- Validate draft
- Submit draft
- View submitted application

After submission, fields shall become immutable except through an approved correction workflow.

---

# 10. Bride and Groom

Store separately as structured person records.

Fields must be configuration-driven where practical.

Initial fields:

- Full legal name
- Date of birth
- Gender where legally required
- Occupation
- Nationality where required
- Previous marital status where required
- Address
- State
- District
- PIN
- Contact information
- Identity-document metadata

Do not model the system around assumptions that fields can never change.

---

# 11. Marriage Details

Capture:

- Date of marriage
- Place
- Venue
- District
- Local jurisdiction
- Registration office
- Registration category/applicable law
- Additional configurable information

---

# 12. Witnesses

Witness requirements must be configurable.

Each witness may contain:

- Name
- DOB/age
- Address
- Contact information
- Relationship where required
- Identity-document metadata
- Supporting photograph/document where required

Backend shall validate configured minimum/maximum witness requirements before submission.

---

# 13. Document Service

Supported initial categories:

```text
BRIDE_IDENTITY
GROOM_IDENTITY
BRIDE_PHOTO
GROOM_PHOTO
MARRIAGE_PHOTO
WITNESS_IDENTITY
WEDDING_INVITATION
MARRIAGE_EVIDENCE
ADDITIONAL_EVIDENCE
```

Document requirements must be configurable.

File binaries must not be stored as PostgreSQL blobs.

Use encrypted object storage.

Database stores:

- Document ID
- Application ID
- Type
- Storage reference
- MIME type
- Size
- SHA-256 hash
- Upload timestamp
- Malware scan status
- OCR status
- Version

---

# 14. Upload Security

Required checks:

- MIME validation
- Extension validation
- Size validation
- Malware scanning
- File signature inspection
- Image decoding
- SHA-256 calculation
- Duplicate-file detection
- Private object storage

Direct public object URLs are prohibited.

Use temporary signed URLs or backend-authorized streaming.

---

# 15. OCR

OCR is an assistive mechanism.

Workflow:

```text
Upload
→ Preprocess
→ OCR
→ Extract fields
→ Generate confidence values
→ Store extraction
→ Citizen/registrar confirms
```

OCR extraction must preserve:

- Original extracted value
- Normalized value
- Confidence
- Source location/document
- Human-confirmed value

OCR must never silently overwrite confirmed citizen data.

Define provider interface:

```text
OcrProvider
```

to allow cloud OCR to later be replaced by government-approved/on-premises OCR.

---

# 16. Validation Engine

Validation rules shall be modular and configurable.

Initial rules:

### Completeness

- Bride details present
- Groom details present
- Marriage details present
- Required evidence present
- Required witnesses present

### Consistency

- Entered name vs extracted name
- Entered DOB vs extracted DOB
- Duplicate documents
- Duplicate submissions

### Age

Calculate age on date of marriage and flag according to configured applicable rules.

Validation output:

```json
{
  "rule": "BRIDE_DOB_MATCH",
  "severity": "WARNING",
  "result": "MISMATCH",
  "humanReviewRequired": true
}
```

Severity:

```text
INFO
WARNING
BLOCKING
```

AI/OCR warnings must not automatically produce legal rejection.

---

# 17. Submission

Before accepting submission:

- Required information complete
- Blocking validations clear
- Required declaration accepted
- Current application version valid

Submission must be idempotent.

Multiple network retries must not create multiple applications.

---

# 18. Registrar Queue

Registrar API shall support:

- Pagination
- Filtering
- Sorting
- Assigned office
- Status
- Submission date
- Aging
- Application number

The registrar shall only access applications permitted by authorization rules.

---

# 19. Registrar Review

Registrar shall be able to retrieve:

- Citizen-entered data
- Original documents
- OCR results
- Validation results
- Correction history
- Previous registrar actions
- Application status history

Registrar decisions require explicit authenticated action.

---

# 20. Correction Workflow

Registrar can create a correction request containing one or more items.

Each item contains:

```text
field/document
reason
instruction
createdBy
createdAt
resolutionStatus
```

Citizen shall only edit fields/documents opened for correction unless policy allows wider edits.

All corrected documents must maintain version history.

---

# 21. Approval

Approval requires:

- Registrar authorization
- Application status UNDER_REVIEW
- All blocking validation requirements resolved
- Required declaration present
- Required registrar confirmation

Approval operation must be atomic and idempotent.

---

# 22. Rejection

Rejection requires:

- Registrar authorization
- Reason code
- Remarks where applicable
- Explicit confirmation

Rejection generates an audit event.

---

# 23. Certificate Generation

Generate a PDF only after authorized approval.

Certificate generation service shall support:

- Template versions
- Configurable fields
- Government-authorized branding
- Certificate number
- Registrar/office metadata
- QR code
- Hash
- Timestamp

Generation must be deterministic for a specific approved application version.

---

# 24. Certificate Number

Provide a configurable numbering strategy.

Example only:

`TS/HYD/MRG/2026/000001`

The numbering implementation must prevent duplicates under concurrency.

---

# 25. QR Verification

QR shall contain an opaque verification reference or secure URL identifier.

Never encode:

- Full Aadhaar number
- Personal document contents
- Authentication token

Public verification response must expose only government-approved certificate information.

---

# 26. Digital Signature

Define integration abstraction:

```text
DigitalSignatureProvider
```

V1 may use a mock/non-production provider.

Production integration only after obtaining approved government signature infrastructure.

A certificate cannot be marked digitally signed unless a successful provider response is cryptographically/verifiably recorded.

---

# 27. Notifications

Create notification abstraction supporting:

- SMS
- Email
- Push notifications later

Notification events include:

- OTP
- Application submitted
- Correction requested
- Correction resubmitted
- Approved
- Rejected
- Certificate available

Notification failure must not roll back successful business transactions.

Use retry/dead-letter handling.

---

# 28. Audit

Audit every sensitive event.

Audit record:

```text
eventId
eventType
actorType
actorId
applicationId
timestamp
source
metadata
correlationId
```

Include:

- Authentication
- Document access
- Application submission
- Correction
- Review
- Approval
- Rejection
- Certificate generation
- Administrative configuration changes

Audit records must be tamper-resistant.

---

# 29. Privacy

Apply:

- Data minimization
- Purpose limitation
- Configurable retention
- Secure deletion
- Aadhaar masking/tokenization
- PII-safe logging

Prohibited in logs:

- OTP
- Aadhaar images
- Full Aadhaar number
- Complete identity-document bodies
- Access tokens

---

# 30. Database

Use PostgreSQL.

Initial schema domains:

```text
users
roles
permissions
user_roles
government_offices

marriage_applications
persons
marriage_details
witnesses

documents
document_versions
ocr_extractions

validation_results

correction_requests
correction_items

registrar_decisions
application_status_history

certificates

notifications

audit_events

configuration
consent_records
```

Database migrations: Flyway.

---

# 31. API

Use REST/JSON.

Base:

`/api/v1`

Main resources:

```text
/auth
/applications
/applications/{id}/bride
/applications/{id}/groom
/applications/{id}/marriage-details
/applications/{id}/witnesses
/applications/{id}/documents
/applications/{id}/validations
/applications/{id}/submit

/registrar/applications
/registrar/applications/{id}/corrections
/registrar/applications/{id}/approve
/registrar/applications/{id}/reject

/certificates
/certificates/{id}
/verification/{verificationId}

/admin/offices
/admin/users
/admin/configuration
```

---

# 32. API Contract

OpenAPI 3.x is mandatory.

OpenAPI shall be the frontend/backend integration contract.

Changes that break existing API consumers require explicit review.

Generate TypeScript frontend models/client from the OpenAPI contract where practical.

---

# 33. Error Contract

All APIs use a consistent error envelope.

```json
{
  "code": "APPLICATION_INVALID_STATE",
  "message": "Application cannot be modified after submission.",
  "correlationId": "..."
}
```

Do not expose Java stack traces or internal infrastructure details.

---

# 34. Concurrency

Use optimistic locking on mutable application aggregates.

Two registrars must not accidentally approve/update the same stale application simultaneously.

---

# 35. Idempotency

Require/support idempotency for:

- Application submission
- Approval
- Certificate generation
- External payment later
- External signature calls

---

# 36. Asynchronous Processing

Use asynchronous jobs for:

- OCR
- Malware scan
- Notifications
- Certificate post-processing
- External integration retries

V1 may use a database-backed job mechanism.

Kafka is not required for MVP.

---

# 37. Observability

Expose:

- Health
- Readiness
- Metrics

Track:

- API latency
- Error rate
- Database latency
- OCR completion
- Upload failures
- Validation failures
- Certificate generation failures
- Notification failures
- Authentication failures

Use structured logs and correlation IDs.

---

# 38. Performance

For initial scale:

- Typical API P95 < 2 seconds excluding external processing
- Search/list P95 < 2 seconds
- Submission API < 5 seconds excluding asynchronous OCR
- Certificate generation target < 10 seconds

Architecture should support substantial growth beyond 200 applications/day without redesign.

---

# 39. Security Testing

Required before production:

- SAST
- Dependency vulnerability scanning
- Secret scanning
- API security testing
- Authentication/authorization testing
- File-upload attack testing
- OWASP testing
- Penetration test

---

# 40. Backend Test Strategy

### Unit tests

Domain logic and validation.

### Module tests

Module boundaries and services.

### Repository tests

PostgreSQL integration.

### API tests

Controller/error/authentication contracts.

### Contract tests

OpenAPI compatibility.

### Security tests

Role/access boundaries.

### Integration tests

Object storage/OCR/notification abstractions.

### Workflow tests

Every allowed and forbidden status transition.

Target business/domain logic coverage should be high, but correctness takes priority over a single coverage percentage.

---

# 41. Infrastructure

Development:

```text
Docker Compose
Spring Boot
PostgreSQL
Redis if required
MinIO
Mock OCR
Mock SMS
```

Production:

```text
Load Balancer
2+ backend instances
PostgreSQL HA/managed equivalent
Private object storage
Secrets manager
Monitoring/logging
Backup
```

Kubernetes is not required for initial pilot.

---

# 42. CI/CD

Every pull request shall execute:

1. Compile
2. Unit tests
3. Integration tests
4. Static analysis
5. Dependency scan
6. OpenAPI validation
7. Docker build

Deployment shall be environment-specific:

```text
dev
test
uat
production
```

Production deployment must require an approval gate.

---

# 43. Definition of Done

A backend story is complete only when:

- Requirements implemented
- API contract updated
- Authorization enforced
- Input validated
- Domain errors handled
- Audit requirements implemented
- Tests pass
- Security checks pass
- Documentation synchronized
- No sensitive logging introduced

---

# 44. MVP Acceptance

Backend MVP is complete when a citizen can:

1. Authenticate
2. Create an application
3. Enter bride/groom/marriage information
4. Add witnesses
5. Upload evidence
6. Validate and submit

and a registrar can:

7. Review it
8. Request corrections
9. Receive corrected application
10. Approve/reject
11. Generate an authorized draft/final certificate according to configured pilot rules

with every significant action auditable.

---

# 45. Explicit MVP Exclusions

Do not build initially:

- Microservices
- Kafka
- Kubernetes unless deployment requires it
- Autonomous AI approval
- Production Aadhaar eKYC without authorization
- Production government digital signature without approved integration
- Blockchain
- Multi-state support
- Complex ML fraud models

---

# 46. AI-SDLC Backend Deliverables

The backend AI-SDLC should produce, in sequence:

```text
PRD
↓
Clarified Requirements
↓
Functional Specification
↓
Solution Design
↓
Domain/Data Design
↓
OpenAPI Contract
↓
Security Threat Model
↓
Implementation Plan
↓
Tasks
↓
Developer Test Plan
↓
Implementation
↓
Code Review
↓
Verification
↓
Documentation Sync
```

The OpenAPI contract is the primary interface between backend and frontend.