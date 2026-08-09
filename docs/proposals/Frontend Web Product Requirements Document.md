# Frontend Web Product Requirements Document
## Auto Marriage Certificate Generation Platform

**Product:** Auto Marriage Certificate Generation Platform  
**Component:** Responsive Web Application  
**Version:** 1.0  
**Framework:** React + TypeScript  
**Build:** Vite  
**Primary Users:** Citizens and Marriage Registrars  
**Initial Geography:** Telangana  
**Backend:** Java 21 + Spring Boot REST APIs

---

# 1. Objective

Build an accessible, responsive web application through which citizens can submit marriage-registration applications and authorized registrars can review and process those applications.

The frontend must optimize for:

- Simple form completion
- Document uploads
- Mobile browsers
- Desktop registrar workflows
- Low-bandwidth conditions
- Accessibility
- Clear error recovery
- Security
- Telugu-ready localization

---

# 2. Technology

Recommended V1 stack:

```text
React
TypeScript
Vite
React Router
TanStack Query
React Hook Form
Zod
Generated OpenAPI TypeScript Client
Vitest
React Testing Library
Playwright
Storybook
```

Styling:

Use either:

- Material UI, recommended for fastest MVP

or

- Tailwind + an accessible component library

Do not build a custom design system from scratch for the MVP.

---

# 3. Frontend Architecture

Organize by feature rather than by technical file type.

```text
src/
├── app/
│   ├── router/
│   ├── providers/
│   └── configuration/
│
├── features/
│   ├── authentication/
│   ├── dashboard/
│   ├── applications/
│   ├── bride/
│   ├── groom/
│   ├── marriage/
│   ├── witnesses/
│   ├── documents/
│   ├── review/
│   ├── corrections/
│   ├── registrar/
│   ├── certificate/
│   └── administration/
│
├── components/
│   ├── form/
│   ├── feedback/
│   ├── navigation/
│   └── layout/
│
├── api/
│   └── generated/
│
├── design-system/
│
├── i18n/
│
└── test/
```

Feature modules should own their UI and feature-specific business presentation logic.

---

# 4. User Experiences

The application provides two primary experiences:

```text
Citizen Portal

and

Registrar Portal
```

They may use the same application and codebase with role-based routing.

---

# 5. Citizen Journey

```text
Landing
↓
Mobile Login / OTP
↓
Citizen Dashboard
↓
New Marriage Application
↓
Bride Details
↓
Groom Details
↓
Marriage Details
↓
Witness Details
↓
Evidence & Documents
↓
Review
↓
Declaration
↓
Submit
↓
Track Application
↓
Correction if required
↓
Certificate
```

---

# 6. Registrar Journey

```text
Official Login
↓
Registrar Dashboard
↓
Application Queue
↓
Application Review
├─ Personal details
├─ Documents
├─ OCR comparison
├─ Validations
└─ Application history
↓
Approve / Correct / Reject
↓
Certificate Preview
↓
Signature/Completion
```

---

# 7. Public Routes

Initial routes:

```text
/
/login
/verify-otp
/help
/verify-certificate/:verificationId
```

---

# 8. Citizen Routes

```text
/citizen/dashboard

/citizen/applications/new

/citizen/applications/:id

/citizen/applications/:id/bride

/citizen/applications/:id/groom

/citizen/applications/:id/marriage

/citizen/applications/:id/witnesses

/citizen/applications/:id/documents

/citizen/applications/:id/review

/citizen/applications/:id/status

/citizen/applications/:id/corrections

/citizen/applications/:id/certificate
```

---

# 9. Registrar Routes

```text
/registrar/dashboard

/registrar/applications

/registrar/applications/:id

/registrar/applications/:id/documents

/registrar/applications/:id/validation

/registrar/applications/:id/history

/registrar/applications/:id/decision
```

---

# 10. Citizen Dashboard

Display:

- Start new application
- Draft applications
- Submitted applications
- Correction-required applications
- Approved applications
- Completed applications

Each card/list item should display only useful information:

- Application number
- Marriage/application type
- Bride/groom names where appropriate
- Status
- Last updated
- Next required action

Prominently highlight applications requiring citizen action.

---

# 11. Application Wizard

Use a step-based form.

Suggested steps:

```text
1. Bride
2. Groom
3. Marriage
4. Witnesses
5. Documents
6. Review
```

Requirements:

- Save draft automatically where practical
- Save explicit progress
- Resume later
- Previous/Next navigation
- Show completion status
- Preserve data after recoverable failures
- Prevent accidental data loss

Do not place the entire application in one giant page.

---

# 12. Bride/Groom Forms

Each form must:

- Use backend-derived/configured requirements where appropriate
- Validate required fields
- Validate formats
- Display clear inline errors
- Allow OCR-populated suggestions
- Clearly identify extracted vs manually entered information

Example:

```text
Full Name

[ Anjali Sharma ]

✓ Matches uploaded identity document
```

or:

```text
Full Name

[ Anjali Sharma ]

⚠ Uploaded document says "Anjali S Sharma"

Please review.
```

The citizen remains in control of confirmation.

---

# 13. Date Input

Date fields must:

- Support keyboard entry
- Provide accessible date picker
- Reject impossible dates
- Display required format clearly
- Avoid locale ambiguity

Use an internally standardized date representation.

---

# 14. Address

Support structured address fields.

Where configured, allow an address extracted from documents to be proposed to the user.

Do not automatically replace citizen-entered data.

---

# 15. Witness UI

Support adding the configured number of witnesses.

Each witness presented as:

```text
Witness 1
Witness 2
Witness 3
```

or dynamically according to backend configuration.

Allow:

- Add
- Edit
- Remove where permitted
- Upload required witness evidence
- Display validation completeness

---

# 16. Document Upload

Document upload is a major product feature.

Support:

- Drag and drop on desktop
- File picker
- Camera capture on supported mobile browsers
- Image preview
- PDF preview
- Upload progress
- Retry
- Replace
- Delete before submission

Display requirements before upload:

```text
Accepted: JPG, PNG, PDF
Maximum size: configured value
Ensure all document corners are visible.
```

---

# 17. Upload States

Every file must visibly represent:

```text
SELECTED
UPLOADING
UPLOADED
PROCESSING
OCR_COMPLETE
FAILED
REQUIRES_REUPLOAD
```

Never leave a citizen wondering whether an upload succeeded.

---

# 18. Upload Reliability

The frontend must gracefully handle:

- Network interruptions
- API timeout
- Duplicate upload
- Unsupported type
- Oversized file
- Backend malware rejection
- OCR failure

OCR failure must not necessarily prevent document storage or human review unless backend policy says otherwise.

---

# 19. Photo Capture

For marriage and identity-supporting photographs:

- Request camera permission only when needed
- Provide file upload alternative
- Show preview
- Allow retake/replacement
- Compress large images client-side where safe
- Do not retain images unnecessarily in browser storage

---

# 20. OCR UX

OCR should reduce typing rather than create confusion.

Display:

```text
We extracted these details from your document.

Name
Anjali Sharma

Date of Birth
12 May 1998

[Use details]
```

Flag low-confidence fields separately.

Do not show artificial precision to citizens if provider confidence is unreliable.

---

# 21. Review Page

Before submission present grouped summary:

```text
Bride
[Edit]

Groom
[Edit]

Marriage
[Edit]

Witnesses
[Edit]

Documents
[Edit]
```

Display blocking issues prominently.

Submission button remains disabled only for true blocking conditions returned by defined validation rules.

---

# 22. Declaration

Citizen must explicitly accept the approved declaration before submission.

Unchecked by default.

Frontend sends declaration/version reference to backend.

---

# 23. Submission

Submission UX must prevent accidental duplicate requests.

On button press:

```text
Submitting...
```

Disable repeated action while request is pending.

Use backend idempotency support.

Successful submission:

```text
Application submitted successfully

Application number:
TS-MRG-2026-XXXXXX
```

---

# 24. Application Status

Provide an understandable timeline.

Example:

```text
✓ Application submitted
✓ Documents received
● Under registrar review
○ Decision pending
○ Certificate
```

Avoid exposing internal backend state terminology unnecessarily.

---

# 25. Correction Experience

When corrections are requested:

Display:

```text
Action Required
```

with exact items:

```text
Bride identity document
Reason: Image is unclear.

[Upload replacement]
```

or:

```text
Bride name
Entered: Anjali Sharma
Registrar note: Please match supporting record.

[Edit]
```

Only editable fields authorized by backend should become editable.

---

# 26. Registrar Dashboard

Desktop/tablet optimized.

Display metrics such as:

- Pending
- Under Review
- Correction Returned
- Aging
- Approved Today

Operational metrics should not unnecessarily expose PII.

---

# 27. Registrar Application Queue

Table/list columns:

```text
Application No.
Submitted
Applicant Names
Office
Status
Age
Flags
Action
```

Functions:

- Search
- Filter
- Sort
- Pagination

Persist sensible filters during navigation.

---

# 28. Registrar Review Layout

Recommended desktop layout:

```text
┌───────────────────────┬────────────────────────┐
│ Application Details   │ Original Document      │
│                       │                        │
│ Citizen value         │ Document preview       │
│ OCR value             │                        │
│ Validation result     │                        │
│                       │                        │
└───────────────────────┴────────────────────────┘
```

This side-by-side comparison is a key productivity feature.

On smaller screens, stack panels vertically.

---

# 29. Registrar Validation Display

Use semantic statuses:

```text
PASS
WARNING
BLOCKING
NOT_CHECKED
```

Do not rely on color alone.

Every warning must have textual explanation.

---

# 30. Registrar Decisions

Actions:

```text
Request Correction
Reject
Approve
```

Destructive/legal actions require confirmation.

Example:

```text
Approve this marriage registration application?

This action will record you as the approving registrar.

[Cancel] [Approve]
```

Approval must never happen from a single accidental tap.

---

# 31. Certificate Screen

Display:

- Certificate status
- Certificate number
- Preview
- Download
- Verification status

Do not attempt client-side legal certificate generation.

PDF comes from backend.

---

# 32. Responsive Design

Minimum target categories:

### Mobile

320px+

### Tablet

768px+

### Desktop

1024px+

Registrar workflow should prioritize tablet/desktop.

Citizen workflow must work exceptionally well on mobile browsers.

---

# 33. Accessibility

Target WCAG 2.2 AA wherever practical/required.

Requirements:

- Semantic HTML
- Keyboard navigation
- Focus management
- Visible focus indicators
- Accessible form labels
- Screen-reader error messages
- Contrast compliance
- Accessible dialogs
- Alt text
- Do not communicate meaning exclusively by color
- Proper heading hierarchy

Accessibility verification is part of AI-SDLC `verify`, not an optional final enhancement.

---

# 34. Localization

Prepare V1 architecture for:

```text
English
Telugu
Urdu if government requires
```

No user-visible strings embedded throughout components.

Use translation keys.

Support Unicode fonts and layouts correctly.

---

# 35. Design System

Create a minimal reusable system:

### Foundations

- Typography
- Spacing
- Breakpoints
- Icons
- Semantic states

### Components

- Button
- Input
- Select
- Date input
- Radio
- Checkbox
- Alert
- Modal
- Card
- Table
- File uploader
- Status chip
- Stepper
- Skeleton/loading state
- Empty state
- Error state

Prefer established accessible primitives over custom controls.

---

# 36. State Management

Use:

### TanStack Query

for server state.

### React Hook Form

for form state.

### Local React state

for transient UI.

Avoid introducing Redux unless genuine cross-application client state later justifies it.

---

# 37. API Integration

Frontend consumes the backend OpenAPI specification.

Preferred workflow:

```text
Backend updates OpenAPI
↓
Contract validation
↓
Generate TypeScript client/types
↓
Frontend compilation detects incompatibilities
```

Do not manually duplicate backend DTOs throughout frontend code.

---

# 38. API Errors

Map backend error codes to usable citizen messages.

Example backend:

```text
DOCUMENT_TOO_LARGE
```

Frontend:

```text
This file is larger than the maximum allowed size.
Please select a smaller file.
```

Unknown errors:

```text
We couldn't complete this action.
Please try again.

Reference: ABC123
```

Reference maps to backend correlation ID.

---

# 39. Authentication Security

Do not store long-lived sensitive authentication information in insecure browser storage.

Architecture must explicitly choose secure token/session handling.

Requirements:

- Session expiry
- Logout
- Unauthorized-response handling
- CSRF strategy as appropriate to authentication design
- XSS prevention
- Content Security Policy
- No sensitive values in URLs

---

# 40. Privacy

Do not persist Aadhaar/document contents unnecessarily in:

- LocalStorage
- analytics tools
- browser console
- error telemetry
- URL parameters

Clear sensitive temporary state when no longer required.

---

# 41. Loading States

Every asynchronous screen/action needs:

- Initial loading
- Inline loading where applicable
- Error
- Empty
- Success

No blank screens.

---

# 42. Offline/Network Handling

V1 is not an offline application.

However:

- Preserve unsaved form state where safe
- Clearly signal network loss
- Retry non-destructive requests
- Do not automatically repeat legal actions such as approval without idempotency guarantees

---

# 43. Frontend Testing

### Unit

Utilities, validators, mappings.

### Component

Forms, upload components, validation display.

### Integration

Feature flows with mocked API.

### Accessibility

Automated accessibility checks plus manual keyboard review.

### E2E

Playwright.

Critical E2E scenarios:

1. Citizen login
2. Create draft
3. Complete bride/groom details
4. Add witnesses
5. Upload documents
6. Review
7. Submit
8. Registrar login
9. Request correction
10. Citizen corrects
11. Registrar approves
12. Certificate becomes available

---

# 44. Visual Regression

Use Storybook and/or Playwright screenshot comparison for critical reusable components and screens.

Visual changes must be intentionally reviewed.

---

# 45. Browser Support

Initial support:

- Current Chrome
- Current Edge
- Current Firefox
- Current Safari

Include Android Chrome as a primary citizen target.

Exact government browser-support policy can later override this matrix.

---

# 46. Performance

Targets:

- Optimize initial bundle
- Lazy-load registrar/admin areas
- Lazy-load document preview functionality
- Avoid loading uploaded full-resolution images unnecessarily
- Compress/upload efficiently

Core pages should remain usable on average mobile connections.

---

# 47. Frontend Logging

Frontend telemetry must record technical events without sending sensitive document/identity values.

Allowed examples:

```text
upload_failed
api_timeout
screen_render_error
```

Not allowed:

```text
aadhaarNumber
document image
OTP
access token
```

---

# 48. Definition of Done

A frontend story is complete only when:

- Acceptance criteria satisfied
- Responsive behavior implemented
- Loading/error/empty states covered
- Keyboard navigation works
- Accessibility checks pass
- API contract respected
- Tests pass
- No sensitive console logging
- Design-system components used where applicable
- E2E updated for critical workflow changes

---

# 49. MVP Screens

### Public

1. Landing
2. Login
3. OTP

### Citizen

4. Dashboard
5. New application
6. Bride
7. Groom
8. Marriage details
9. Witnesses
10. Documents
11. Review
12. Submission confirmation
13. Status
14. Correction
15. Certificate

### Registrar

16. Dashboard
17. Application queue
18. Application review
19. Document comparison
20. Correction dialog
21. Approval/rejection
22. Certificate preview

Approximately 20–25 principal screens/states.

---

# 50. MVP Exclusions

Do not initially implement:

- Native mobile app
- Complex animations
- Bespoke design system
- Offline-first architecture
- AI chatbot
- Voice assistant
- Face-recognition UI
- Multi-state theming
- Extensive government analytics

---

# 51. Frontend AI-SDLC

Use the same AI-SDLC but extend each stage.

## Clarify

Generate:

- Personas
- User journeys
- Screen constraints
- Device/browser targets
- Accessibility requirements

## Spec

Generate:

- Route requirements
- Screen specifications
- Form fields
- User interactions
- Loading states
- Error states
- Empty states
- Acceptance criteria

## Design

Generate:

- Information architecture
- Route map
- Component hierarchy
- State ownership
- Design-system usage
- Responsive behavior

## Contracts

Consume:

- OpenAPI

Generate:

- TypeScript client
- Request/response types
- Error mappings

## Plan

Define:

- Feature implementation order
- Shared component dependencies
- API dependencies

## Tasks

Create small vertical tasks rather than huge "implement page" tasks.

## Test Plan

Include:

- Unit
- Component
- Accessibility
- Integration
- Responsive
- E2E
- Visual regression

## Implement

Implement one feature/task at a time.

## Review

Review:

- Functional correctness
- Component boundaries
- Accessibility
- Responsive behavior
- Security
- UX states
- Design consistency

## Verify

Run:

```text
typecheck
lint
unit tests
component tests
build
accessibility checks
Playwright E2E
visual regression
```

## Sync

Ensure:

- OpenAPI client current
- Documentation current
- Storybook current
- Route/screen inventory current

## Converge

Remove:

- Duplicate components
- Dead states
- Unused CSS
- inconsistent patterns
- manual API typings
- UX inconsistencies

---

# 52. AI-SDLC Frontend Deliverables

```text
Frontend PRD
↓
User Journey Specification
↓
Route/Screen Specification
↓
Design System Specification
↓
Component Architecture
↓
OpenAPI Client Contract
↓
Frontend Security Requirements
↓
Implementation Plan
↓
Tasks
↓
Frontend Test Plan
↓
Implementation
↓
UX/Accessibility/Code Review
↓
E2E Verification
↓
Documentation Sync
```

This becomes the frontend equivalent of the current backend-focused AI-SDLC.