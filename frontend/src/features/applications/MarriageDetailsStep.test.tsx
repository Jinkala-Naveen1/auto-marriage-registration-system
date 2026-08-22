import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { MarriageDetailsStep } from './MarriageDetailsStep'

test('marriage step requires date, place, and venue before save', async () => {
  const save = vi.fn(async () => undefined)
  render(<MarriageDetailsStep value={{}} onSave={save} onPrevious={vi.fn()} />)
  await userEvent.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(await screen.findAllByText(/required or invalid/i)).toHaveLength(3)
  expect(save).not.toHaveBeenCalled()
})
