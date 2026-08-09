# Backend Platform Requirements

## Document control

| Field | Value |
|---|---|
| Title | Auto Marriage Certificate Generation Platform — Backend Requirements |
| Functional area | Backend platform baseline |
| Version | 1.0 |
| Status | Review |
| Owner | Product / Government programme owner |
| Last updated | 2026-08-09 |

## 1. Overview

The backend shall support the complete digital marriage-registration lifecycle for an initial Telangana pilot: citizen authentication, application preparation, evidence submission, validation, registrar review, corrections, approval or rejection, and certificate generation. Automation may assist officials, but only an authorized registrar may approve an application or cause a legally effective certificate to be issued.

This document is the requirements baseline. It does not authorize production integrations, define final legal policy, or claim that the current prototype meets these requirements.

## 2. Background and context

The repository contains an end-to-end prototype with OTP login, an in-memory application workflow, registrar actions, draft certificate identifiers, and basic automated tests. The target platform requires durable PostgreSQL persistence, secure object storage, configurable policy, production-grade security and audit controls, and replaceable external-provider integrations.

Initial assumptions from the approved proposal:

- Java 21, Spring Boot, PostgreSQL, and a modular-monolith architecture.
- Initial volume of approximately 100–200 applications per day.
- A responsive web application is the primary initial consumer; mobile and government integrations may follow.
- The platform supports Telangana initially and must not silently generalize legal rules to other jurisdictions.

## 3. Scope

### 3.1 In scope

- A requirements baseline for backend roles, lifecycle, domain data, evidence, validation, registrar processing, certificates, audit, privacy, operations, and quality.
- Explicit separation of MVP obligations from deferred or approval-dependent integrations.
- Acceptance criteria suitable for decomposition into implementation tickets.
- Documentation of the relationship between the existing prototype and the target system.

### 3.2 Out of scope

- Production implementation under `dev-001`.
- Final OpenAPI schemas, database schema, architecture decisions, or deployment manifests.
- Autonomous AI approval or rejection.
- Production Aadhaar eKYC, government digital-signature infrastructure, payment processing, biometrics, blockchain, multi-state support, and complex fraud models.
- A legal determination that generated certificates are valid without authorized registrar action and approved government infrastructure.

## 4. Key definitions

| Term | Definition |
|---|---|
| Application | The aggregate representing one marriage-registration request and its lifecycle. |
| Citizen | A user who prepares, submits, corrects, and tracks their own application. |
| Registrar | An authorized official who reviews applications for permitted offices and makes explicit decisions. |
| Government administrator | An authorized user who manages offices, officials, configuration, and operational reporting. |
| Auditor | A read-only user with access limited to authorized audit information. |
| Blocking validation | A rule failure that prevents submission or approval until resolved. |
| Assistive extraction | OCR-derived information retained with provenance and confidence, requiring human confirmation where used. |
| Certificate | A versioned PDF artifact generated only after authorized approval; production legal effect depends on approved signing infrastructure and policy. |

## 5. High-level flow

1. A citizen authenticates and creates or resumes a draft application.
2. The citizen enters party, marriage, witness, and evidence information.
3. The system securely processes uploads, performs assistive extraction, and evaluates configured validations.
4. The citizen resolves blocking issues, accepts required declarations, and submits idempotently.
5. An authorized registrar reviews the submitted application for a permitted office.
6. The registrar requests bounded corrections, rejects with a reason, or explicitly approves.
7. After approval, the system generates a deterministic, traceable certificate artifact and exposes only approved verification data.
8. Significant actions are authorized, timestamped, correlated, and audited throughout.

## 6. User stories and acceptance criteria

### US-1 — Authenticate and authorize users

The platform shall authenticate citizens using mobile OTP for V1 and isolate official authentication behind a replaceable boundary. Backend authorization shall enforce roles, permissions, ownership, and office scope.

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-1.1 | A citizen requests or verifies an OTP | Authentication is processed | Expiry, retry limits, rate limiting, token rotation, revocation, and lock protection are enforced without logging OTPs or tokens. |
| AC-1.2 | Any authenticated actor invokes a protected operation | Authorization is evaluated | The backend enforces role, permission, ownership, and office scope rather than relying on client visibility. |
| AC-1.3 | Official authentication changes in a later deployment | A new approved provider is configured | Citizen authentication and domain behavior can remain unchanged behind the official-authentication boundary. |

### US-2 — Prepare and manage an application

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-2.1 | An authenticated citizen | They create, save, resume, validate, or view their own draft | Partial progress is preserved and access is limited to the owning citizen or an authorized official. |
| AC-2.2 | An application is submitted | A normal update is attempted | Submitted fields are immutable except through an authorized correction workflow. |
| AC-2.3 | Two clients modify the same mutable application version | A stale write is attempted | Optimistic concurrency rejects the stale operation with a domain error. |

### US-3 — Capture parties, marriage details, and witnesses

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-3.1 | A citizen prepares an application | Bride, groom, and marriage information is entered | Structured person, address, identity-metadata, marriage, jurisdiction, office, category, and configurable additional fields are retained. |
| AC-3.2 | Witness policy is configured | Witnesses are added or submission is attempted | Configured witness fields and minimum/maximum counts are enforced. |
| AC-3.3 | Legal or policy fields change | Configuration is versioned | The domain is not constrained by an assumption that initial fields are permanently fixed. |

### US-4 — Manage evidence securely

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-4.1 | A user uploads evidence | The upload is accepted | MIME, extension, size, signature, decoding, malware, hash, and duplicate checks are applied according to configuration. |
| AC-4.2 | Evidence is stored | A binary or metadata record is persisted | Binaries use encrypted private object storage; PostgreSQL stores metadata, status, hash, storage reference, and version rather than blobs. |
| AC-4.3 | A user requests evidence | Access is authorized | Access uses short-lived signed URLs or authorized streaming; direct public object URLs are prohibited. |
| AC-4.4 | Evidence is corrected | A new version is uploaded | Prior versions and their audit history remain traceable. |

### US-5 — Use OCR as an assistive service

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-5.1 | Eligible evidence is uploaded | OCR processing completes | Original and normalized values, confidence, source location, and human-confirmed values are retained with provenance. |
| AC-5.2 | OCR output differs from confirmed citizen data | Results are presented or reprocessed | OCR never silently overwrites confirmed data or directly determines a legal outcome. |
| AC-5.3 | An OCR provider is replaced | A conforming provider is configured | Domain workflows continue through a provider abstraction. |

### US-6 — Validate application readiness

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-6.1 | Application data or evidence changes | Validation runs | Configurable completeness, consistency, duplicate, and age-on-marriage-date rules emit INFO, WARNING, or BLOCKING results. |
| AC-6.2 | An AI/OCR-derived warning exists | A legal decision is made | The warning requires human review where configured and never automatically rejects the application. |
| AC-6.3 | Blocking validation remains unresolved | Submission or approval is attempted | The operation is rejected with a stable domain error. |

### US-7 — Submit an application

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-7.1 | Required information, evidence, witnesses, declarations, and validations are satisfied | The citizen submits the current version | The application enters the submitted workflow exactly once. |
| AC-7.2 | A network retry repeats the same submission | The idempotency key and request are replayed | No duplicate application or transition is created and a consistent result is returned. |

### US-8 — Enforce the lifecycle

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-8.1 | An actor requests a status transition | The state machine evaluates it | Only an authorized transition from the current state succeeds. |
| AC-8.2 | A transition succeeds | State is committed | Actor, timestamp, prior and new states, correlation identifier, and audit event are recorded atomically where required. |
| AC-8.3 | A transition is invalid | The request is rejected | A stable domain error is returned without exposing internal implementation details. |

### US-9 — Review applications as a registrar

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-9.1 | A registrar opens their queue | They filter, sort, or paginate | Only applications for permitted offices are returned with supported status, date, age, and application-number criteria. |
| AC-9.2 | An authorized registrar reviews an application | Detail is requested | Entered data, original evidence, OCR, validations, correction history, decisions, and status history are available according to authorization. |
| AC-9.3 | Two registrars act on stale versions | A decision is submitted | Concurrency controls prevent conflicting decisions. |

### US-10 — Request and resolve corrections

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-10.1 | An application is under review | A registrar requests corrections | Each item identifies the field or document, reason, instruction, actor, time, and resolution state. |
| AC-10.2 | A citizen responds to a correction | Changes are submitted | Editing is limited to opened items unless policy explicitly permits wider changes, and document versions remain traceable. |
| AC-10.3 | Corrections are resubmitted | Review resumes | The lifecycle and complete correction history remain auditable. |

### US-11 — Approve or reject explicitly

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-11.1 | An authorized registrar reviews an eligible UNDER_REVIEW application | Approval is explicitly confirmed | Approval is atomic, idempotent, and succeeds only after blocking requirements and required declarations/confirmations are resolved. |
| AC-11.2 | An authorized registrar elects to reject | A reason code, required remarks, and confirmation are supplied | Rejection is recorded with an audit event. |
| AC-11.3 | Automation produces a recommendation | No registrar has explicitly acted | The application is not approved, rejected, or legally certified automatically. |

### US-12 — Generate and verify certificates

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-12.1 | A specific application version has authorized approval | Certificate generation runs | A deterministic PDF is produced from a versioned template with a unique concurrency-safe number, office/registrar metadata, timestamp, hash, and QR reference. |
| AC-12.2 | Generation or signing is retried | The same idempotent request is processed | Duplicate certificate numbers and conflicting artifacts are prevented. |
| AC-12.3 | A verification reference is queried | Public verification succeeds | Only government-approved certificate information is returned; Aadhaar data, document contents, and authentication material are excluded. |
| AC-12.4 | A signature provider reports success | Signature state is recorded | The certificate is marked signed only when cryptographically verifiable provider evidence is retained. |

### US-13 — Notify without coupling business success

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-13.1 | OTP or an application lifecycle event requires notification | A configured channel is available | The system invokes the replaceable SMS/email provider and can add push later. |
| AC-13.2 | Notification delivery fails | The business transaction has committed | The transaction remains successful and delivery is retried or dead-lettered with operational visibility. |

### US-14 — Audit and protect sensitive information

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-14.1 | Authentication, document access, workflow, certificate, or configuration activity occurs | The action completes or fails sensitively | A tamper-resistant audit record captures event, actor, application, time, source, metadata, and correlation ID as applicable. |
| AC-14.2 | PII or identity information is processed | Data is stored, logged, retained, or deleted | Data minimization, purpose limitation, masking/tokenization, configurable retention, secure deletion, and PII-safe logging apply. |
| AC-14.3 | An error is returned | The client receives a failure | A consistent code/message/correlation-ID envelope is used without stack traces, secrets, or infrastructure details. |

### US-15 — Configure policy and administration

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-15.1 | A government administrator is authorized | Offices, officials, evidence, validation, witness, numbering, or template configuration changes | Versioned configuration changes are validated and audited. |
| AC-15.2 | An auditor requests information | Access is authorized | Read-only audit access is limited to the permitted scope. |

### US-16 — Persist and process reliably

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-16.1 | Domain state is committed | The service restarts or runs on multiple instances | Durable PostgreSQL persistence preserves state and Flyway manages schema evolution. |
| AC-16.2 | OCR, malware scanning, notifications, certificate post-processing, or external retries are needed | Work is queued | Asynchronous processing is observable, retryable, and safe to replay; Kafka is not required for MVP. |
| AC-16.3 | A retriable external or business operation is repeated | Idempotency is evaluated | Submission, approval, certificate generation, and later payment/signature calls do not create duplicate effects. |

### US-17 — Operate and observe the platform

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-17.1 | Operators inspect a running instance | Health, readiness, metrics, or structured logs are queried | Correlation-aware signals cover API/database latency, failures, async processing, validation, certificate, notification, and authentication outcomes. |
| AC-17.2 | The initial pilot operates at expected load | Performance is measured excluding explicitly asynchronous external work | Typical API and list/search P95 are under 2 seconds, submission under 5 seconds, and certificate generation targets under 10 seconds. |
| AC-17.3 | Production is deployed | Availability and data protection controls are configured | Multiple backend instances, managed/HA PostgreSQL, private object storage, secrets management, monitoring, and backup are supported without requiring Kubernetes for the pilot. |

### US-18 — Maintain contracts and delivery quality

| AC ID | Given | When | Then |
|---|---|---|---|
| AC-18.1 | A non-operational REST API is designed or changed | It is delivered | Versioned REST/JSON and OpenAPI 3.x remain the reviewed frontend/backend contract, with breaking changes explicitly reviewed. |
| AC-18.2 | A pull request changes backend behavior | CI runs | Compilation, unit/integration tests, static analysis, dependency and secret scanning, OpenAPI validation, and container build are executed as applicable. |
| AC-18.3 | Production deployment is requested | The pipeline reaches production | Environment-specific configuration and an explicit production approval gate are enforced. |
| AC-18.4 | A backend implementation ticket is declared done | Completion is reviewed | Requirements, authorization, validation, errors, audit, tests, security checks, contracts, and dependent documentation are synchronized. |

## 7. Open items and dependencies

| ID | Topic | Owner | Status |
|---|---|---|---|
| OI-1 | Confirm authoritative Telangana legal rules, declarations, evidence, age handling, and certificate fields. | Product / Legal | Open; required before production implementation |
| OI-2 | Select approved citizen and official identity providers and define assurance levels. | Security / Government | Open; provider boundaries remain required |
| OI-3 | Select production object storage, malware scanning, OCR, SMS/email, and digital-signature providers. | Architecture / Government | Open; mocks permitted outside production |
| OI-4 | Define retention schedules, deletion exceptions, public verification fields, and audit-access policy. | Privacy / Legal | Open |
| OI-5 | Decompose this baseline into independently deliverable capability tickets. | Product / Engineering | Next step after requirements approval |

## 8. Explicit out-of-scope decisions

- `dev-001` produces documentation only; it does not modify runtime behavior.
- The existing prototype is evidence of current state, not proof of production readiness.
- Architecture, contracts, test plans, and implementation shall be produced by later capability tickets rather than treating this platform-wide baseline as one implementation unit.
- No requirement permits autonomous legal decisions.
