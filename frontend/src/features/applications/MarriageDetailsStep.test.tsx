import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService } from '../../api/applicationModels'
import { MarriageDetailsStep } from './MarriageDetailsStep'

function service(): ApplicationService {
  return {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(),
    listEvidence: vi.fn(async () => []), uploadEvidence: vi.fn(), acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(),
    getExtraction: vi.fn(),
  }
}

test('marriage step requires date, place, and venue before save', async () => {
  const save = vi.fn(async () => undefined)
  render(<AppProviders><MarriageDetailsStep value={{}} onSave={save} onPrevious={vi.fn()}
    applications={service()} applicationId="app-marriage-1" /></AppProviders>)
  await userEvent.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(await screen.findAllByText(/required or invalid/i)).toHaveLength(3)
  expect(save).not.toHaveBeenCalled()
})
