import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import { EVIDENCE_TYPES, type ApplicationService, type CitizenApplication } from '../../api/applicationModels'
import { completeDraft } from './applicationTestFixtures'
import { ApplicationReviewStep } from './ApplicationReviewStep'
import { BackendServiceError } from '../../api/http/apiClient'

const application: CitizenApplication = { id: 'app-1', applicationNumber: 'MAR-1', status: 'DRAFT', draft: completeDraft(), version: 7, updatedAt: '2026-08-22T10:00:00Z' }
const items = EVIDENCE_TYPES.map((type) => ({ type, originalFilename: `${type}.pdf`, reference: `ref-${type}`, status: 'PROVIDED' as const, version: 1, createdAt: application.updatedAt, updatedAt: application.updatedAt }))

test('requires both declarations before idempotent submission', async () => {
  const applications: ApplicationService = {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(), listEvidence: vi.fn(async () => items),
    uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(async () => undefined), submit: vi.fn(async () => ({ ...application, status: 'SUBMITTED' })),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(), getExtraction: vi.fn(),
  }
  const submitted = vi.fn()
  render(<AppProviders><ApplicationReviewStep application={application} applications={applications} onPrevious={vi.fn()} onSubmitted={submitted} /></AppProviders>)
  const submit = await screen.findByRole('button', { name: /submit application/i })
  expect(submit).toBeDisabled()
  const user = userEvent.setup()
  await user.click(screen.getByLabelText(/information is accurate/i))
  await user.click(screen.getByLabelText(/both parties consent/i))
  await user.click(submit)
  expect(applications.acceptDeclarations).toHaveBeenCalledWith('app-1')
  expect(applications.submit).toHaveBeenCalledWith('app-1', 7, expect.stringMatching(/^wizard-/))
  expect(submitted).toHaveBeenCalledOnce()
})

test('links submission readiness violations back to the affected step', async () => {
  const applications: ApplicationService = {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(), listEvidence: vi.fn(async () => items),
    uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(async () => undefined),
    submit: vi.fn(async () => { throw new BackendServiceError({ status: 400, code: 'SUBMISSION_NOT_READY', validationErrors: [{ field: 'bride.legalName' }] }) }),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(), getExtraction: vi.fn(),
  }
  const onGoToStep = vi.fn()
  render(<AppProviders><ApplicationReviewStep application={application} applications={applications} onPrevious={vi.fn()} onSubmitted={vi.fn()} onGoToStep={onGoToStep} /></AppProviders>)
  const user = userEvent.setup()
  await user.click(await screen.findByLabelText(/information is accurate/i))
  await user.click(screen.getByLabelText(/both parties consent/i))
  await user.click(screen.getByRole('button', { name: /submit application/i }))
  const summary = await screen.findByRole('heading', { name: /items to correct/i })
  expect(summary.closest('[role="alert"]')).toHaveFocus()
  expect(screen.queryByText('bride.legalName')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /bride legal name/i }))
  expect(onGoToStep).toHaveBeenCalledWith('bride')
})

test('notifies the session boundary when evidence loading returns unauthorized', async () => {
  const applications = serviceWithEvidenceFailure(new BackendServiceError({ status: 401 }))
  const onUnauthenticated = vi.fn()
  render(<AppProviders><ApplicationReviewStep application={{ ...application, id: 'auth-app' }} applications={applications} onPrevious={vi.fn()} onSubmitted={vi.fn()} onUnauthenticated={onUnauthenticated} /></AppProviders>)
  await waitFor(() => expect(onUnauthenticated).toHaveBeenCalled())
})

function serviceWithEvidenceFailure(error: Error): ApplicationService {
  return {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(),
    listEvidence: vi.fn(async () => { throw error }), uploadEvidence: vi.fn(),
    acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(), getExtraction: vi.fn(),
  }
}
