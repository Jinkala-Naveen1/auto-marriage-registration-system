import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { EvidenceChecklist } from './EvidenceChecklist'

test('lets the citizen choose and upload a required document', async () => {
  const upload = vi.fn(async () => undefined)
  render(<EvidenceChecklist items={[]} onUpload={upload} />)
  const user = userEvent.setup()
  const file = new File(['%PDF-document'], 'bride-id.pdf', { type: 'application/pdf' })

  await user.upload(screen.getByLabelText(/choose bride identity document/i), file)
  expect(screen.getByText('bride-id.pdf')).toBeVisible()
  await user.click(screen.getByRole('button', { name: /upload bride identity/i }))

  expect(upload).toHaveBeenCalledWith('BRIDE_IDENTITY', file, 0)
})

test('shows an uploaded document and offers to replace it', () => {
  render(<EvidenceChecklist items={[{
    type: 'BRIDE_IDENTITY', originalFilename: 'bride-id.pdf', reference: 'opaque-reference',
    status: 'PROVIDED', version: 2, createdAt: '2026-08-22T10:00:00Z', updatedAt: '2026-08-22T10:01:00Z',
  }]} onUpload={vi.fn()} />)

  expect(screen.getByText('bride-id.pdf')).toBeVisible()
  expect(screen.getByLabelText(/choose replacement bride identity document/i)).toHaveAttribute('type', 'file')
})

test('rejects unsupported file types before upload', async () => {
  const upload = vi.fn(async () => undefined)
  render(<EvidenceChecklist items={[]} onUpload={upload} />)
  const user = userEvent.setup({ applyAccept: false })

  await user.upload(screen.getByLabelText(/choose bride identity document/i), new File(['text'], 'identity.txt', { type: 'text/plain' }))

  expect(await screen.findByText('Choose a PDF, JPG, or PNG file.')).toBeVisible()
  expect(upload).not.toHaveBeenCalled()
})
