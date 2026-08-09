# Spec: dev-001 — Backend Project Requirements Documents

status: approved
type: brownfield-enhancement
ticket: dev-001
opened: 2026-08-09

## References

prd: `docs/requirements/functional-areas/Backend Platform Requirements.md`
solution-doc: `docs/proposals/Backend Product Requirements Document.md`
--tests: dev
--threshold: 95

## Scope

### Delivery slice

- **This ticket delivers:** An authoritative, reviewable backend PRD and AI-SDLC specification that distinguish the existing prototype from the production target and support later capability decomposition.
- **Hard dependencies:** The supplied backend proposal and evidence from the current repository; no other specification.
- **Enables later:** Separate tickets for identity/access, application domain, evidence/OCR, validation, registrar workflow, certificate/verification, notifications/audit, persistence/operations, contracts, and testing.
- **Persistence mode:** `living-spec` — documentation establishes and maintains the capability baseline; no runtime state changes.

### In scope

- AC-1.1–AC-18.4 from the backend PRD.
- Explicit MVP boundaries, legal/human-decision safeguards, current-state gaps, dependencies, and deferred production integrations.
- Traceable documentation artifacts for `dev-001`.

### Out of scope

- Runtime code, database migrations, API contracts, architecture documents, deployment configuration, or automated tests.
- Resolving legal, privacy, identity-provider, signature-provider, or government-integration decisions without their accountable owners.
- Treating the complete platform baseline as a single implementation increment.

## Acceptance criteria

| AC range | Statement | Status | Notes |
|---|---|---|---|
| AC-1.1–AC-1.3 | Authentication boundaries and backend authorization are specified. | active | Implementation deferred to capability ticket. |
| AC-2.1–AC-2.3 | Draft ownership, mutability, and concurrency requirements are specified. | active | Implementation deferred. |
| AC-3.1–AC-3.3 | Party, marriage, witness, and configurability requirements are specified. | active | Implementation deferred. |
| AC-4.1–AC-4.4 | Secure evidence validation, storage, access, and versioning are specified. | active | Implementation deferred. |
| AC-5.1–AC-5.3 | Assistive OCR provenance and provider boundaries are specified. | active | Implementation deferred. |
| AC-6.1–AC-6.3 | Configurable validation and human-review safeguards are specified. | active | Implementation deferred. |
| AC-7.1–AC-7.2 | Submission preconditions and idempotency are specified. | active | Implementation deferred. |
| AC-8.1–AC-8.3 | Authorized, auditable state transitions and domain errors are specified. | active | Implementation deferred. |
| AC-9.1–AC-9.3 | Registrar queue, review detail, office scope, and concurrency are specified. | active | Implementation deferred. |
| AC-10.1–AC-10.3 | Bounded correction requests, responses, and history are specified. | active | Implementation deferred. |
| AC-11.1–AC-11.3 | Explicit registrar approval/rejection and the ban on autonomous decisions are specified. | active | Implementation deferred. |
| AC-12.1–AC-12.4 | Deterministic certificates, numbering, verification, and signing evidence are specified. | active | Production signing approval remains external. |
| AC-13.1–AC-13.2 | Replaceable notifications and failure isolation are specified. | active | Implementation deferred. |
| AC-14.1–AC-14.3 | Audit, privacy, safe logging, and error-envelope requirements are specified. | active | Retention policy remains an owned open item. |
| AC-15.1–AC-15.2 | Versioned administration and scoped auditor access are specified. | active | Implementation deferred. |
| AC-16.1–AC-16.3 | Durable persistence, async processing, and replay safety are specified. | active | Implementation deferred. |
| AC-17.1–AC-17.3 | Observability, performance targets, and production topology are specified. | active | Infrastructure selection remains downstream. |
| AC-18.1–AC-18.4 | Contract, CI/CD, approval-gate, and definition-of-done requirements are specified. | active | Implementation deferred. |

## Impact flags

no-structural-change: true
no-api-change: true

The flags describe this ticket’s delivery slice: it changes documentation only. Later implementation tickets will independently assess structural and API impact.

## Assumptions

- The supplied proposal is the authoritative source for the target backend baseline.
- The repository’s current code and README are authoritative only for current prototype behavior.
- “Documentation only” means no design, contract, plan, task, implementation, or test artifacts for the production system are silently generated under this ticket.
- Requirements that depend on legal or government approval remain explicit open items rather than inferred decisions.

## Clarified decisions

| ID | Question | Decision |
|---|---|---|
| Q1 | Should `dev-001` only deliver backend requirements/specification documents, or also implement the full production backend? | Documentation only. Decompose implementation into separate capability tickets. |
| Q2 | May the backend proposal be used to author the missing PRD and may project context be bootstrapped? | Yes. |

## Open questions

- [ ] Which accountable product/legal owner will approve the PRD? — needed before the requirements baseline becomes Approved.
- [ ] What ticket set and implementation order will own each capability? — needed after this documentation specification is approved.

## Out-of-scope items (explicit)

- Production backend implementation: requires decomposed capability tickets.
- Detailed architecture, data model, and OpenAPI: belong to later ticket design/contract phases.
- Dev test-plan and test code: no production type changes exist in this documentation-only slice.
- Provider selection and government/legal policy decisions: require accountable external owners.
