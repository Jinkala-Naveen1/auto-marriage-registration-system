import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService } from '../../api/applicationModels'
import { PartyDetailsStep } from './PartyDetailsStep'

function service(): ApplicationService {
  return {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(),
    listEvidence: vi.fn(async () => []), uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(),
    getExtraction: vi.fn(),
  }
}

test('bride step exposes saved values and prevents an invalid mobile save', async () => {
  const save = vi.fn(async () => undefined)
  render(<AppProviders><PartyDetailsStep party="bride" value={{ legalName: 'Anita', dateOfBirth: '1995-05-10', mobileNumber: '' }}
    onSave={save} onPrevious={vi.fn()} applications={service()} applicationId="app-party-1" /></AppProviders>)
  expect(screen.getByLabelText(/bride legal name/i)).toHaveValue('Anita')
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/bride mobile number/i), '123')
  await user.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(await screen.findByText(/10 digits/i)).toBeVisible()
  expect(save).not.toHaveBeenCalled()
})
