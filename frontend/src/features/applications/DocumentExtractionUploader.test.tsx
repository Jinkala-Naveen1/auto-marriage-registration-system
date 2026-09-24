import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService, DocumentExtraction } from '../../api/applicationModels'
import { DocumentExtractionUploader } from './DocumentExtractionUploader'

const FIELDS = [
  { key: 'legalName' as const, label: 'Bride legal name' },
  { key: 'dateOfBirth' as const, label: 'Bride date of birth' },
  { key: 'identityValue' as const, label: 'Bride identity value' },
]

function service(overrides: Partial<ApplicationService> = {}): ApplicationService {
  return {
    createDraft: vi.fn(), getDraft: vi.fn(), getStatus: vi.fn(), updateDraft: vi.fn(),
    listEvidence: vi.fn(async () => []), uploadEvidence: vi.fn(async () => undefined),
    acceptDeclarations: vi.fn(), submit: vi.fn(),
    getLatestSubmission: vi.fn(), getSubmission: vi.fn(), getSubmissionDocument: vi.fn(),
    getExtraction: vi.fn(),
    ...overrides,
  }
}

function renderUploader(applications: ApplicationService, onApply = vi.fn()) {
  return render(<AppProviders>
    <DocumentExtractionUploader applications={applications} applicationId="app-extract-1"
      evidenceType="BRIDE_IDENTITY" label="Bride identity document" fields={FIELDS} onApply={onApply} />
  </AppProviders>)
}

test('uploading a photo shows the found fields and applies them on request', async () => {
  const onApply = vi.fn()
  const extraction: DocumentExtraction = {
    processingStatus: 'OCR_COMPLETE',
    fields: {
      legalName: 'Anjali Rao', dateOfBirth: '1996-04-12', identityValue: '123456789012',
      addressLine1: null, city: null, state: null, postalCode: null,
      marriageDate: null, venue: null, place: null,
    },
  }
  const applications = service({ getExtraction: vi.fn(async () => extraction) })
  renderUploader(applications, onApply)

  const user = userEvent.setup()
  const file = new File(['identity photo'], 'identity.jpg', { type: 'image/jpeg' })
  await user.upload(screen.getByLabelText(/upload bride identity document to auto-fill/i), file)

  expect(applications.uploadEvidence).toHaveBeenCalledWith('app-extract-1', 'BRIDE_IDENTITY', file, 0)
  expect(await screen.findByText(/we found these details/i)).toBeVisible()
  expect(screen.getByText('Anjali Rao')).toBeVisible()
  expect(screen.getByText('123456789012')).toBeVisible()

  await user.click(screen.getByRole('button', { name: /apply to form/i }))
  expect(onApply).toHaveBeenCalledWith(extraction.fields)
  expect(await screen.findByText(/applied to the form below/i)).toBeVisible()
})

test('a failed extraction shows a fallback note instead of an error', async () => {
  const applications = service({
    getExtraction: vi.fn(async () => ({ processingStatus: 'OCR_FAILED', fields: null }) satisfies DocumentExtraction),
  })
  renderUploader(applications)

  const user = userEvent.setup()
  await user.upload(screen.getByLabelText(/upload bride identity document to auto-fill/i),
    new File(['identity photo'], 'identity.jpg', { type: 'image/jpeg' }))

  expect(await screen.findByText(/couldn't read this automatically/i)).toBeVisible()
  expect(screen.queryByText(/we found these details/i)).not.toBeInTheDocument()
})

test('rejects an unsupported file type before uploading', async () => {
  const applications = service()
  renderUploader(applications)
  const user = userEvent.setup({ applyAccept: false })

  await user.upload(screen.getByLabelText(/upload bride identity document to auto-fill/i),
    new File(['text'], 'identity.txt', { type: 'text/plain' }))

  expect(await screen.findByText('Choose a PDF, JPG, or PNG file.')).toBeVisible()
  expect(applications.uploadEvidence).not.toHaveBeenCalled()
})

test('shows a processing indicator while extraction is pending', async () => {
  const applications = service({
    getExtraction: vi.fn(async () => ({ processingStatus: 'OCR_PROCESSING', fields: null }) satisfies DocumentExtraction),
  })
  renderUploader(applications)

  const user = userEvent.setup()
  await user.upload(screen.getByLabelText(/upload bride identity document to auto-fill/i),
    new File(['identity photo'], 'identity.jpg', { type: 'image/jpeg' }))

  await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent(/reading the document/i))
})
