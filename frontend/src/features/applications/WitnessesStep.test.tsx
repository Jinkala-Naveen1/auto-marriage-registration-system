import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { WitnessesStep } from './WitnessesStep'

test('witness step preserves two required rows and supports adding another', async () => {
  const save = vi.fn(async () => undefined)
  const witnesses = [
    { id: '00000000-0000-0000-0000-000000000011', legalName: 'One' },
    { id: '00000000-0000-0000-0000-000000000012', legalName: 'Two' },
  ]
  render(<WitnessesStep value={witnesses} onSave={save} onPrevious={vi.fn()} />)
  expect(screen.getAllByRole('group', { name: /witness \d/i })).toHaveLength(2)
  await userEvent.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(save).toHaveBeenCalledOnce()
  await userEvent.click(screen.getByRole('button', { name: /add witness/i }))
  expect(screen.getAllByRole('group', { name: /witness \d/i })).toHaveLength(3)
  expect(screen.getAllByRole('button', { name: /remove witness/i })).toHaveLength(1)
  expect(screen.getByLabelText(/witness 1 identity type/i)).toBeInTheDocument()
  expect(screen.getByLabelText(/witness 1 address line 1/i)).toBeInTheDocument()
})
