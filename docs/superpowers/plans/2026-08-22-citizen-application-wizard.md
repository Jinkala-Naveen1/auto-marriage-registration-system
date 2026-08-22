# Citizen Application Wizard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the citizen application coming-soon page with a localized, accessible, backend-connected wizard that creates, saves, resumes, completes, and submits applications.

**Architecture:** A route-based React wizard owns one focused form per draft section while TanStack Query owns authoritative server state. A stable `ApplicationService` isolates UI code from generated OpenAPI types and implements draft versions, evidence versions, declarations, and idempotent submission through the existing cookie/CSRF client.

**Tech Stack:** React 19, TypeScript 5.9, React Router 7, Material UI 9, React Hook Form 7, Zod 3, TanStack Query 5, openapi-fetch, Vitest/Testing Library, Playwright, Spring Boot/PostgreSQL backend.

**Spec:** `docs/superpowers/specs/2026-08-22-citizen-application-wizard-design.md`

## Global Constraints

- Evidence is metadata simulation only; display “Demo only—no file is uploaded.”
- Never accept or send binary content, base64, filesystem paths, URLs, or caller-selected storage references.
- Create canonical routes under `/citizen/applications/{applicationId}/edit/{step}`.
- The backend response is authoritative after every save; never increment versions client-side.
- Use quoted `If-Match` for draft writes and a retained idempotency key for submit retries.
- Support English and Telugu for all new user-facing copy.
- Preserve protected-route, cookie/CSRF, session-expiry, error-normalization, and accessibility behavior.
- Do not implement correction/resubmission, detailed history, certificate, public verification, registrar, storage, OCR, signing, or payment UI in this slice.
- Do not commit `.idea` files or unrelated workspace changes.

## File Structure

- `frontend/src/api/applicationModels.ts`: stable frontend draft/evidence/declaration types and closed constants.
- `frontend/src/api/services.ts`: adds `ApplicationService` to the existing service composition.
- `frontend/src/api/backendServices.ts`: generated-client adapter for create/read/update/evidence/declarations/submit.
- `frontend/src/features/applications/applicationSchemas.ts`: Zod schemas matching backend constraints.
- `frontend/src/features/applications/draftProgress.ts`: immutable draft defaults, step ordering, merge, and route selection.
- `frontend/src/features/applications/ApplicationWizardPage.tsx`: query/mutation orchestration and route dispatch.
- `frontend/src/features/applications/ApplicationWizardLayout.tsx`: responsive semantic stepper and shared actions.
- `frontend/src/features/applications/*Step.tsx`: one form per application, party, marriage, witness, and review responsibility.
- `frontend/src/features/applications/applicationTestFixtures.ts`: deterministic test-only draft and service fixtures.
- `frontend/src/app/App.tsx`: protected wizard routes.
- `frontend/src/features/dashboard/DashboardPage.tsx`: resume/correct links.
- `frontend/src/i18n/resources.ts`: English/Telugu wizard copy.
- `frontend/e2e/citizen-application.spec.ts`: deterministic wizard journey.
- `frontend/e2e/live-application.spec.ts`: live Spring/PostgreSQL journey.

---

### Task 1: Stable Application Service and Backend Adapter

**Files:**
- Modify: `scripts/export-openapi.ps1`
- Modify: `frontend/src/api/generated/schema.d.ts` (regenerated from the live backend contract)
- Modify: `frontend/src/api/generated/schema.contract.test.ts`
- Create: `frontend/src/api/applicationModels.ts`
- Modify: `frontend/src/api/services.ts`
- Modify: `frontend/src/api/backendServices.ts`
- Create: `frontend/src/api/applicationServices.test.ts`

**Interfaces:**
- Produces: `ApplicationService` with `createDraft`, `getDraft`, `updateDraft`, `listEvidence`, `provideEvidence`, `acceptDeclarations`, and `submit`.
- Produces: `CitizenDraft`, `CitizenApplication`, `EvidenceItem`, `EvidenceType`, `WizardStep`, `EVIDENCE_TYPES`.
- Consumes: existing `createApiClient`, generated `paths`, `throwBackendError`, cookie/CSRF middleware.

- [ ] **Step 1: Write failing adapter tests**

Assert exact paths, payloads, and headers with a typed fake client:

```ts
it('updates a draft with the authoritative quoted version', async () => {
  const client = fakeApiClient({ data: applicationResponse({ version: 4 }) })
  await createBackendServices(client).applications.updateDraft('app-1', 3, draft())
  expect(client.PUT).toHaveBeenCalledWith('/api/applications/{id}', {
    params: { path: { id: 'app-1' }, header: { 'If-Match': '"3"' } },
    body: draft(), signal: undefined,
  })
})

it('submits with a quoted version and retained idempotency key', async () => {
  const client = fakeApiClient({ data: applicationResponse({ status: 'SUBMITTED' }) })
  await createBackendServices(client).applications.submit('app-1', 7, 'wizard-submit-123')
  expect(client.POST).toHaveBeenCalledWith('/api/applications/{id}/submit', {
    params: { path: { id: 'app-1' }, header: {
      'If-Match': '"7"', 'Idempotency-Key': 'wizard-submit-123',
    } }, signal: undefined,
  })
})
```

Also assert evidence requests contain only `originalFilename` and `expectedVersion`, declaration acceptance sends exactly both closed types, response versions are mapped, and backend errors use `throwBackendError`.

Add a generated-contract assertion for the citizen evidence, declaration, and submit paths.

- [ ] **Step 2: Run RED**

Run: `npm run test:run -- src/api/applicationServices.test.ts`

Expected: compilation fails because `applications` and the stable models do not exist.

- [ ] **Step 3: Regenerate the authoritative OpenAPI types**

Extend `scripts/export-openapi.ps1` required paths with:

```powershell
'/api/applications/{applicationId}/evidence'
'/api/applications/{applicationId}/evidence/{type}'
'/api/applications/{applicationId}/declarations'
```

Start the backend with the local profile, export `/v3/api-docs` to `build/openapi.json`,
then run `npm run api:generate`. Confirm the generated paths include citizen evidence,
declarations, draft create/read/update, and submit.

- [ ] **Step 4: Implement stable models and service port**

Define the closed contracts:

```ts
export const WIZARD_STEPS = ['application', 'bride', 'groom', 'marriage', 'witnesses', 'review'] as const
export type WizardStep = typeof WIZARD_STEPS[number]
export const EVIDENCE_TYPES = [
  'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'BRIDE_AGE_PROOF',
  'GROOM_AGE_PROOF', 'ADDRESS_PROOF', 'MARRIAGE_EVIDENCE',
] as const
export type EvidenceType = typeof EVIDENCE_TYPES[number]

export interface ApplicationService {
  createDraft(draft: CitizenDraft, signal?: AbortSignal): Promise<CitizenApplication>
  getDraft(id: string, signal?: AbortSignal): Promise<CitizenApplication>
  updateDraft(id: string, version: number, draft: CitizenDraft, signal?: AbortSignal): Promise<CitizenApplication>
  listEvidence(id: string, signal?: AbortSignal): Promise<EvidenceItem[]>
  provideEvidence(id: string, type: EvidenceType, originalFilename: string,
    expectedVersion: number, signal?: AbortSignal): Promise<EvidenceItem>
  acceptDeclarations(id: string, signal?: AbortSignal): Promise<void>
  submit(id: string, version: number, idempotencyKey: string,
    signal?: AbortSignal): Promise<CitizenApplication>
}
```

Map generated `ApplicationResponse` and `EvidenceResponse` into stable models. Reject missing IDs, versions, or drafts through existing safe backend-error handling.

- [ ] **Step 5: Run GREEN**

Run: `npm run test:run -- src/api/applicationServices.test.ts src/api/backendServices.test.ts`

Expected: all adapter tests pass.

- [ ] **Step 6: Commit**

```powershell
git add scripts/export-openapi.ps1 frontend/src/api/generated frontend/src/api/applicationModels.ts frontend/src/api/services.ts frontend/src/api/backendServices.ts frontend/src/api/applicationServices.test.ts
git commit -m "feat: add citizen application service adapter"
```

### Task 2: Draft Defaults, Progress, and Validation

**Files:**
- Create: `frontend/src/features/applications/draftProgress.ts`
- Create: `frontend/src/features/applications/draftProgress.test.ts`
- Create: `frontend/src/features/applications/applicationSchemas.ts`
- Create: `frontend/src/features/applications/applicationSchemas.test.ts`
- Create: `frontend/src/features/applications/applicationTestFixtures.ts`

**Interfaces:**
- Produces: `emptyDraft()`, `mergeStep(draft, step, values)`, `nextStep(step)`, `safeStep(value, draft)`, and step schemas.
- Consumes: `CitizenDraft`, `WizardStep`, and backend constraints represented in generated OpenAPI.

- [ ] **Step 1: Write failing progress tests**

```ts
it('merges one section without discarding saved sections', () => {
  const original = completeDraft()
  const updated = mergeStep(original, 'bride', { ...original.bride, legalName: 'Anita Rao' })
  expect(updated.bride.legalName).toBe('Anita Rao')
  expect(updated.groom).toEqual(original.groom)
  expect(updated.progress.currentStep).toBe('GROOM')
  expect(updated.progress.completedSections).toContain('BRIDE')
})

it('falls back to the saved step for an unknown route segment', () => {
  expect(safeStep('unknown', draftAt('MARRIAGE'))).toBe('marriage')
})
```

- [ ] **Step 2: Write failing schema tests**

Test valid and invalid application, party, marriage, and witness values. Include required legal name, ISO date, 10-digit optional mobile, maximum lengths, safe identity metadata, at least two named witnesses, and marriage-date adulthood checks on final review.

- [ ] **Step 3: Run RED**

Run: `npm run test:run -- src/features/applications/draftProgress.test.ts src/features/applications/applicationSchemas.test.ts`

Expected: modules are missing.

- [ ] **Step 4: Implement immutable helpers and schemas**

Use a deterministic empty draft:

```ts
export function emptyDraft(): CitizenDraft {
  return {
    schemaVersion: 1,
    application: { applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: '', registrationOffice: '' },
    bride: emptyParty(), groom: emptyParty(),
    marriage: { marriageDate: '', place: '', venue: '', category: '', jurisdiction: '' },
    witnesses: [emptyWitness(), emptyWitness()],
    progress: { currentStep: 'APPLICATION', completedSections: [] },
  }
}
```

Keep validation messages as translation keys such as `validation.required`, `validation.mobile`, `validation.minimumWitnesses`, and `validation.adultOnMarriageDate`.

- [ ] **Step 5: Run GREEN and commit**

Run: `npm run test:run -- src/features/applications/draftProgress.test.ts src/features/applications/applicationSchemas.test.ts`

```powershell
git add frontend/src/features/applications/draftProgress.ts frontend/src/features/applications/draftProgress.test.ts frontend/src/features/applications/applicationSchemas.ts frontend/src/features/applications/applicationSchemas.test.ts frontend/src/features/applications/applicationTestFixtures.ts
git commit -m "feat: define citizen wizard draft rules"
```

### Task 3: Wizard Routing, Creation, Resume, and Shared Layout

**Files:**
- Create: `frontend/src/features/applications/ApplicationWizardPage.tsx`
- Create: `frontend/src/features/applications/ApplicationWizardLayout.tsx`
- Create: `frontend/src/features/applications/ApplicationWizardPage.test.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/app/App.test.tsx`

**Interfaces:**
- Produces: `ApplicationWizardPage({ services, mode: 'new' | 'edit' })` and semantic layout.
- Consumes: Task 1 service, Task 2 helpers, protected session routing.

- [ ] **Step 1: Write failing route tests**

```tsx
it('creates once and redirects to the canonical application step', async () => {
  renderApp('/citizen/applications/new', servicesWithCreatedDraft('app-42'))
  expect(await screen.findByRole('heading', { name: /application details/i })).toBeVisible()
  expect(window.location.pathname).toBe('/citizen/applications/app-42/edit/application')
  expect(services.applications.createDraft).toHaveBeenCalledTimes(1)
})

it('loads an existing draft on a direct resume route', async () => {
  renderApp('/citizen/applications/app-42/edit/marriage', servicesWithDraft('app-42'))
  expect(await screen.findByRole('heading', { name: /marriage details/i })).toBeVisible()
})
```

Assert loading, retry, not-found, unauthenticated, invalid-step redirect, Previous navigation, and `aria-current="step"`.

- [ ] **Step 2: Run RED**

Run: `npm run test:run -- src/features/applications/ApplicationWizardPage.test.tsx src/app/App.test.tsx`

Expected: the existing coming-soon assertion passes but new wizard assertions fail.

- [ ] **Step 3: Implement orchestration and layout**

Use query keys `['citizen-application', id]` and `['application-evidence', id]`. The new route creates only after the authenticated page mounts, then `replace` navigates to the canonical path. Layout renders an ordered step list, one `h1`, a live save status, and a focused error alert with Retry.

- [ ] **Step 4: Run GREEN and commit**

Run: `npm run test:run -- src/features/applications/ApplicationWizardPage.test.tsx src/app/App.test.tsx`

```powershell
git add frontend/src/features/applications/ApplicationWizardPage.tsx frontend/src/features/applications/ApplicationWizardLayout.tsx frontend/src/features/applications/ApplicationWizardPage.test.tsx frontend/src/app/App.tsx frontend/src/app/App.test.tsx
git commit -m "feat: route citizen application wizard"
```

### Task 4: Application, Bride, and Groom Steps

**Files:**
- Create: `frontend/src/features/applications/ApplicationDetailsStep.tsx`
- Create: `frontend/src/features/applications/PartyDetailsStep.tsx`
- Create: `frontend/src/features/applications/ApplicationDetailsStep.test.tsx`
- Create: `frontend/src/features/applications/PartyDetailsStep.test.tsx`
- Modify: `frontend/src/features/applications/ApplicationWizardPage.tsx`

**Interfaces:**
- Produces: validated application and reusable bride/groom forms.
- Consumes: `onSave(step, values): Promise<void>`, current draft, React Hook Form schemas.

- [ ] **Step 1: Write failing component tests**

Test visible saved defaults, localized labels, required errors, mobile input semantics, disabled duplicate submission, preservation of values on failure, and successful save/navigation. Name the party form with a `party: 'bride' | 'groom'` prop and assert its heading/field names change without duplicating logic.

- [ ] **Step 2: Run RED**

Run: `npm run test:run -- src/features/applications/ApplicationDetailsStep.test.tsx src/features/applications/PartyDetailsStep.test.tsx`

Expected: components are missing.

- [ ] **Step 3: Implement minimal forms**

Register stable field paths such as `legalName`, `dateOfBirth`, `mobileNumber`, `identity.type`, `identity.value`, and `address.line1`. Submit through `handleSubmit(values => onSave(step, values))`; do not mutate the shared draft directly.

- [ ] **Step 4: Run GREEN and commit**

Run: `npm run test:run -- src/features/applications/ApplicationDetailsStep.test.tsx src/features/applications/PartyDetailsStep.test.tsx src/features/applications/ApplicationWizardPage.test.tsx`

```powershell
git add frontend/src/features/applications/ApplicationDetailsStep.tsx frontend/src/features/applications/PartyDetailsStep.tsx frontend/src/features/applications/ApplicationDetailsStep.test.tsx frontend/src/features/applications/PartyDetailsStep.test.tsx frontend/src/features/applications/ApplicationWizardPage.tsx
git commit -m "feat: add application and party wizard steps"
```

### Task 5: Marriage and Witness Steps

**Files:**
- Create: `frontend/src/features/applications/MarriageDetailsStep.tsx`
- Create: `frontend/src/features/applications/WitnessesStep.tsx`
- Create: `frontend/src/features/applications/MarriageDetailsStep.test.tsx`
- Create: `frontend/src/features/applications/WitnessesStep.test.tsx`
- Modify: `frontend/src/features/applications/ApplicationWizardPage.tsx`

**Interfaces:**
- Produces: marriage date/place/venue/category/jurisdiction form and dynamic witness form.
- Consumes: Task 2 schemas and shared `onSave` orchestration.

- [ ] **Step 1: Write failing tests**

Test date input semantics, required place/venue, exactly two initial witnesses, add/remove behavior with a minimum of two, stable witness UUID preservation, named-witness validation, pending state, and save/navigation.

- [ ] **Step 2: Run RED**

Run: `npm run test:run -- src/features/applications/MarriageDetailsStep.test.tsx src/features/applications/WitnessesStep.test.tsx`

Expected: components are missing.

- [ ] **Step 3: Implement forms**

Use `useFieldArray({ name: 'witnesses' })`. Create new witness IDs with `crypto.randomUUID()` once when Add witness is clicked; never regenerate existing IDs during renders or saves.

- [ ] **Step 4: Run GREEN and commit**

Run: `npm run test:run -- src/features/applications/MarriageDetailsStep.test.tsx src/features/applications/WitnessesStep.test.tsx src/features/applications/ApplicationWizardPage.test.tsx`

```powershell
git add frontend/src/features/applications/MarriageDetailsStep.tsx frontend/src/features/applications/WitnessesStep.tsx frontend/src/features/applications/MarriageDetailsStep.test.tsx frontend/src/features/applications/WitnessesStep.test.tsx frontend/src/features/applications/ApplicationWizardPage.tsx
git commit -m "feat: add marriage and witness wizard steps"
```

### Task 6: Evidence, Declarations, Review, and Submission

**Files:**
- Create: `frontend/src/features/applications/ApplicationReviewStep.tsx`
- Create: `frontend/src/features/applications/EvidenceChecklist.tsx`
- Create: `frontend/src/features/applications/ApplicationReviewStep.test.tsx`
- Create: `frontend/src/features/applications/EvidenceChecklist.test.tsx`
- Modify: `frontend/src/features/applications/ApplicationWizardPage.tsx`

**Interfaces:**
- Produces: six-item metadata checklist, declarations, summary, edit links, idempotent submit action.
- Consumes: Task 1 evidence/declaration/submit service and Task 2 final readiness schema.

- [ ] **Step 1: Write failing evidence tests**

```tsx
it('sends filename metadata without reading or sending file content', async () => {
  renderChecklist()
  await user.type(screen.getByLabelText(/bride identity filename/i), 'bride-id.pdf')
  await user.click(screen.getByRole('button', { name: /save bride identity/i }))
  expect(services.applications.provideEvidence).toHaveBeenCalledWith(
    'app-1', 'BRIDE_IDENTITY', 'bride-id.pdf', 0, expect.anything(),
  )
  expect(screen.getByText(/demo only—no file is uploaded/i)).toBeVisible()
})
```

Test unsafe filenames, replacement version, stale reload, all six labels, no file input, and no URL/path/content fields.

- [ ] **Step 2: Write failing review/submission tests**

Test edit links, two required declaration checkboxes, disabled submit before completion, one declaration API request, retained idempotency key across a retry, backend violation summary focus, and successful navigation to dashboard with a submitted confirmation.

- [ ] **Step 3: Run RED**

Run: `npm run test:run -- src/features/applications/EvidenceChecklist.test.tsx src/features/applications/ApplicationReviewStep.test.tsx`

Expected: review components are missing.

- [ ] **Step 4: Implement review workflow**

Use text fields with filename validation, not `<input type="file">`. Calculate `expectedVersion` from the matching server evidence item or `0`. Generate one key per submit attempt group:

```ts
const submitKey = useRef(`wizard-${crypto.randomUUID()}`)
await applications.submit(application.id, application.version, submitKey.current)
```

Retain the key after recoverable network failure and replace it only after a definitive non-retryable response or successful submission.

- [ ] **Step 5: Run GREEN and commit**

Run: `npm run test:run -- src/features/applications/EvidenceChecklist.test.tsx src/features/applications/ApplicationReviewStep.test.tsx src/features/applications/ApplicationWizardPage.test.tsx`

```powershell
git add frontend/src/features/applications/ApplicationReviewStep.tsx frontend/src/features/applications/EvidenceChecklist.tsx frontend/src/features/applications/ApplicationReviewStep.test.tsx frontend/src/features/applications/EvidenceChecklist.test.tsx frontend/src/features/applications/ApplicationWizardPage.tsx
git commit -m "feat: submit citizen application evidence workflow"
```

### Task 7: Dashboard Resume, Localization, and Accessibility

**Files:**
- Modify: `frontend/src/features/dashboard/DashboardPage.tsx`
- Modify: `frontend/src/features/dashboard/DashboardPage.test.tsx`
- Modify: `frontend/src/i18n/resources.ts`
- Modify: `frontend/src/test/accessibility.test.tsx`
- Modify: `frontend/README.md`

**Interfaces:**
- Produces: Continue links, complete English/Telugu copy, automated accessibility evidence.
- Consumes: canonical wizard routes and application summary next actions.

- [ ] **Step 1: Write failing dashboard and accessibility tests**

Assert draft cards link to `/citizen/applications/{id}/edit/{savedStep}` (default to `application` when summary lacks progress), submitted cards have no edit link, all wizard screens have no serious Axe violations, and English/Telugu keys resolve without falling back to raw key names.

- [ ] **Step 2: Run RED**

Run: `npm run test:run -- src/features/dashboard/DashboardPage.test.tsx src/test/accessibility.test.tsx`

Expected: resume links and wizard accessibility fixture are absent.

- [ ] **Step 3: Implement resume links and translations**

Replace the empty-dashboard coming-soon copy with a start-application prompt. Add translation keys for every heading, field, helper, evidence type, declaration, validation, save state, conflict, review, and submit message in both locales.

- [ ] **Step 4: Run GREEN and commit**

Run: `npm run test:run -- src/features/dashboard/DashboardPage.test.tsx src/test/accessibility.test.tsx`

```powershell
git add frontend/src/features/dashboard/DashboardPage.tsx frontend/src/features/dashboard/DashboardPage.test.tsx frontend/src/i18n/resources.ts frontend/src/test/accessibility.test.tsx frontend/README.md
git commit -m "feat: complete localized citizen wizard experience"
```

### Task 8: Browser Journeys and Full Verification

**Files:**
- Create: `frontend/e2e/citizen-application.spec.ts`
- Create: `frontend/e2e/live-application.spec.ts`
- Modify: `frontend/e2e/mockBackend.ts`
- Modify: `frontend/playwright.integration.config.ts`
- Modify: `README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/frontend-02-citizen-application-wizard/context.md`
- Create: `specs/frontend-02-citizen-application-wizard/test-plan-dev.md`

**Interfaces:**
- Consumes: all public UI and backend APIs delivered by Tasks 1–7.
- Produces: deterministic and live proof of create/save/resume/evidence/declaration/submit.

- [ ] **Step 1: Write the deterministic Playwright journey**

Authenticate, start an application, complete each step, reload after Bride to prove resume,
provide six filenames, accept both declarations, submit, and assert the dashboard shows
SUBMITTED. Intercept requests and assert no request contains `content`, `base64`, `path`,
`url`, or a caller-provided reference.

- [ ] **Step 2: Run RED**

Run: `npx playwright test e2e/citizen-application.spec.ts --reporter=line`

Expected: journey fails until mock routes and the complete UI flow exist.

- [ ] **Step 3: Complete deterministic mock behavior and run GREEN**

Extend the in-memory mock backend with draft versions, evidence versions, declarations,
submission readiness, and persisted state across page reload within the test.

Run: `npx playwright test e2e/citizen-application.spec.ts --reporter=line`

Expected: journey passes on desktop and mobile projects.

- [ ] **Step 4: Write and run the live integration journey**

Use the local OTP, Spring API, and PostgreSQL. Complete the same primary workflow and assert
the final dashboard state after a real browser reload.

Run: `npm run e2e:integration -- --grep "citizen application wizard" --reporter=line`

Expected: live journey passes.

- [ ] **Step 5: Synchronize delivery documentation**

Document the wizard routes, metadata-only evidence boundary, run commands, completed scope,
and remaining correction/certificate work. Mark the citizen-wizard gap resolved without
closing object storage, OCR, signing, or legal issuance gaps.

- [ ] **Step 6: Run full verification**

```powershell
npm run typecheck
npm run lint
npm run test:run
npm run build
npm run e2e
npm run e2e:integration
..\backend\mvnw.cmd -f ..\backend\pom.xml test
docker compose -f ..\docker-compose.yml config --quiet
git diff --check
```

Expected: all commands exit `0`; Maven reports zero failures/errors/skips; frontend tests,
deterministic Playwright, and live integration all pass.

- [ ] **Step 7: Commit**

```powershell
git add frontend/e2e frontend/playwright.integration.config.ts README.md docs/context.md docs/implementation/gaps.md specs/frontend-02-citizen-application-wizard
git commit -m "test: verify citizen application wizard end to end"
```

## Final Acceptance

- Start new application no longer renders coming-soon.
- A citizen can create, save, reload, resume, and complete every typed draft section.
- Draft and evidence optimistic versions come only from backend responses.
- Six metadata-only evidence entries and both declarations are required before submit.
- Submission is idempotent and produces a submitted dashboard application.
- English/Telugu, keyboard, mobile layout, error recovery, and accessibility are verified.
- No binary, base64, path, URL, or caller-selected storage reference is accepted or sent.
- Frontend, backend, Compose, deterministic browser, and live integration verification pass.
