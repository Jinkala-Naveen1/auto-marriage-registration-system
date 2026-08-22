import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { EvidenceChecklist } from './EvidenceChecklist'

test('saves filename metadata without exposing a file-content control', async () => {
  const save = vi.fn(async () => undefined)
  render(<EvidenceChecklist items={[]} onSave={save} />)
  expect(screen.getByText(/demo only—no file is uploaded/i)).toBeVisible()
  expect(document.querySelector('input[type="file"]')).toBeNull()
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/bride identity filename/i), 'bride-id.pdf')
  await user.click(screen.getByRole('button', { name: /save bride identity/i }))
  expect(save).toHaveBeenCalledWith('BRIDE_IDENTITY', 'bride-id.pdf', 0)
})

test('rejects path and URL-like filename metadata', async () => {
  const save = vi.fn(async () => undefined)
  render(<EvidenceChecklist items={[]} onSave={save} />)
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/bride identity filename/i), '../private.pdf')
  await user.click(screen.getByRole('button', { name: /save bride identity/i }))
  expect(await screen.findByText(/filename only/i)).toBeVisible()
  expect(save).not.toHaveBeenCalled()
})
