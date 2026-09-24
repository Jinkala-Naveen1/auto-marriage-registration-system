import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { describe, expect, test, vi } from 'vitest'
import { StrictMode } from 'react'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService, CitizenApplication } from '../../api/applicationModels'
import { completeDraft } from './applicationTestFixtures'
import { ApplicationWizardPage } from './ApplicationWizardPage'
import { BackendServiceError } from '../../api/http/apiClient'

const application: CitizenApplication = {
  id: '00000000-0000-0000-0000-000000000042', applicationNumber: 'MAR-42', status: 'DRAFT',
  draft: completeDraft(), version: 3, updatedAt: '2026-08-22T10:00:00Z',
}

function service(overrides: Partial<ApplicationService> = {}): ApplicationService {
  return {
    createDraft: vi.fn(async () => application), getDraft: vi.fn(async () => application), getStatus: vi.fn(),
    updateDraft: vi.fn(async () => application), listEvidence: vi.fn(async () => []),
    uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(),
    getExtraction: vi.fn(), ...overrides,
  }
}

function Location() { return <output data-testid="location">{useLocation().pathname}</output> }

function renderWizard(initial: string, applications: ApplicationService, onUnauthenticated = vi.fn()) {
  return render(<StrictMode><AppProviders><MemoryRouter initialEntries={[initial]}><Routes>
    <Route path="citizen/applications/new" element={<ApplicationWizardPage applications={applications} mode="new" />} />
    <Route path="citizen/applications/:applicationId/edit/:step" element={<><ApplicationWizardPage applications={applications} mode="edit" onUnauthenticated={onUnauthenticated} /><Location /></>} />
  </Routes></MemoryRouter></AppProviders></StrictMode>)
}

describe('application wizard routing', () => {
  test('creates once and replaces the new route with the canonical first step', async () => {
    const applications = service()
    renderWizard('/citizen/applications/new', applications)
    expect(await screen.findByRole('heading', { name: /application details/i })).toBeVisible()
    expect(await screen.findByTestId('location')).toHaveTextContent('/citizen/applications/00000000-0000-0000-0000-000000000042/edit/application')
    expect(applications.createDraft).toHaveBeenCalledTimes(1)
  })

  test('loads an existing draft directly at the requested step', async () => {
    const applications = service()
    renderWizard('/citizen/applications/00000000-0000-0000-0000-000000000042/edit/marriage', applications)
    expect(await screen.findByRole('heading', { name: /marriage details/i })).toBeVisible()
    expect(applications.getDraft).toHaveBeenCalledWith('00000000-0000-0000-0000-000000000042', expect.any(AbortSignal))
    expect(screen.getByRole('listitem', { name: /marriage details/i })).toHaveAttribute('aria-current', 'step')
  })

  test('redirects an unknown step to saved progress', async () => {
    const applications = service()
    renderWizard('/citizen/applications/00000000-0000-0000-0000-000000000042/edit/unknown', applications)
    await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/edit/witnesses'))
  })

  test('notifies the session boundary when loading a draft returns unauthorized', async () => {
    const onUnauthenticated = vi.fn()
    renderWizard('/citizen/applications/00000000-0000-0000-0000-000000000099/edit/application', service({
      getDraft: vi.fn(async () => { throw new BackendServiceError({ status: 401 }) }),
    }), onUnauthenticated)
    await waitFor(() => expect(onUnauthenticated).toHaveBeenCalled())
  })
})
