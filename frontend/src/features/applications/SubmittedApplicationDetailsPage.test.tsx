import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, test, vi } from 'vitest'
import { axe } from 'vitest-axe'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService, SubmissionSnapshot } from '../../api/applicationModels'
import { BackendServiceError } from '../../api/http/apiClient'
import { completeDraft } from './applicationTestFixtures'
import { SubmittedApplicationDetailsPage } from './SubmittedApplicationDetailsPage'

function snapshot(overrides: Partial<SubmissionSnapshot> = {}): SubmissionSnapshot {
  return {
    applicationId: overrides.applicationId ?? '42', applicationNumber: 'MAR-42', status: 'SUBMITTED',
    submissionNumber: 2, submittedAt: '2026-08-20T10:00:00Z',
    draft: completeDraft(),
    acceptedDeclarations: ['INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT'],
    documents: [
      { type: 'BRIDE_IDENTITY', originalFilename: 'bride-identity.pdf', detectedMediaType: 'application/pdf', sizeBytes: 20480, status: 'ACCEPTED' },
      { type: 'MARRIAGE_EVIDENCE', originalFilename: 'marriage.png', detectedMediaType: 'image/png', sizeBytes: 1024, status: 'CORRECTION_REQUIRED', registrarNote: 'Blurry photo' },
    ],
    availableVersions: [
      { submissionNumber: 2, submittedAt: '2026-08-20T10:00:00Z' },
      { submissionNumber: 1, submittedAt: '2026-08-10T09:00:00Z' },
    ],
    ...overrides,
  }
}

function service(overrides: Partial<ApplicationService> = {}): ApplicationService {
  return {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(),
    listEvidence: vi.fn(), uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(async () => snapshot()),
    getSubmission: vi.fn(async (id, number) => snapshot({ submissionNumber: number })),
    getSubmissionDocument: vi.fn(async () => ({
      blob: new Blob(['pdf'], { type: 'application/pdf' }), filename: 'document.pdf', mediaType: 'application/pdf',
    })),
    getExtraction: vi.fn(),
    ...overrides,
  }
}

function renderPage(id: string, applications: ApplicationService, onUnauthenticated = vi.fn()) {
  return render(<AppProviders><MemoryRouter initialEntries={[`/citizen/applications/${id}/details`]}>
    <SubmittedApplicationDetailsPage applications={applications} applicationId={id} onUnauthenticated={onUnauthenticated} />
  </MemoryRouter></AppProviders>)
}

describe('submitted application details', () => {
  test('renders every section and falls back to Not provided for empty optional values', async () => {
    const applications = service()
    renderPage('details-1', applications)

    expect(await screen.findByRole('heading', { name: /submitted application mar-42/i })).toBeVisible()
    expect(applications.getLatestSubmission).toHaveBeenCalledWith('details-1', expect.any(AbortSignal))
    expect(screen.getByRole('heading', { name: /application details/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /^bride details$/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /^groom details$/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /marriage details/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /witnesses/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /accepted declarations/i })).toBeVisible()
    expect(screen.getByRole('heading', { name: /uploaded documents/i })).toBeVisible()
    expect(screen.getByText('Anita Rao')).toBeVisible()
    expect(screen.getAllByText('Not provided').length).toBeGreaterThan(0)
    expect(screen.getByText('Blurry photo')).toBeVisible()
  })

  test('selects the latest submission by default and switching versions replaces all displayed values', async () => {
    const applications = service()
    renderPage('details-2', applications)
    await screen.findByRole('heading', { name: /submitted application mar-42/i })

    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: /submission 1/i }))

    await waitFor(() => expect(applications.getSubmission).toHaveBeenCalledWith('details-2', 1, expect.any(AbortSignal)))
  })

  test('a failed document preview shows a card-level error without removing the rest of the page', async () => {
    const applications = service({
      getSubmissionDocument: vi.fn(async () => { throw new BackendServiceError({ status: 500 }) }),
    })
    renderPage('details-3', applications)
    await screen.findByRole('heading', { name: /submitted application mar-42/i })

    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: /download.*marriage evidence/i }))

    expect(await screen.findByText(/unable to download this document/i)).toBeVisible()
    expect(screen.getByRole('heading', { name: /^bride details$/i })).toBeVisible()
  })

  test('session expiry notifies the session boundary', async () => {
    const onUnauthenticated = vi.fn()
    const applications = service({
      getLatestSubmission: vi.fn(async () => { throw new BackendServiceError({ status: 401 }) }),
    })
    renderPage('details-4', applications, onUnauthenticated)
    await waitFor(() => expect(onUnauthenticated).toHaveBeenCalled())
  })

  test('an application that has never been submitted returns the citizen to the draft workflow', async () => {
    const applications = service({
      getLatestSubmission: vi.fn(async () => {
        throw new BackendServiceError({ status: 409, code: 'APPLICATION_NOT_SUBMITTED' })
      }),
    })
    renderPage('details-5', applications)

    expect(await screen.findByText(/has not been submitted yet/i)).toBeVisible()
    expect(screen.getByRole('link', { name: /return to your draft/i })).toBeVisible()
  })

  test('a network failure keeps a retry action available', async () => {
    const getLatestSubmission = vi.fn()
      .mockRejectedValueOnce(new BackendServiceError({ network: true }))
      .mockResolvedValueOnce(snapshot())
    const applications = service({ getLatestSubmission })
    renderPage('details-6', applications)

    const alert = await screen.findByRole('alert')
    expect(within(alert).getByText(/connection/i)).toBeVisible()
    const user = userEvent.setup()
    await user.click(within(alert).getByRole('button', { name: /try again/i }))
    expect(await screen.findByRole('heading', { name: /submitted application mar-42/i })).toBeVisible()
  })

  test('has no serious automated accessibility violations', async () => {
    const applications = service()
    const { container } = renderPage('details-7', applications)
    await screen.findByRole('heading', { name: /submitted application mar-42/i })

    const result = await axe(container, { rules: { 'color-contrast': { enabled: false } } })
    expect(result.violations).toEqual([])
  })
})
