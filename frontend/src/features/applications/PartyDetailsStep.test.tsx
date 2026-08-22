import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { PartyDetailsStep } from './PartyDetailsStep'

test('bride step exposes saved values and prevents an invalid mobile save', async () => {
  const save = vi.fn(async () => undefined)
  render(<PartyDetailsStep party="bride" value={{ legalName: 'Anita', dateOfBirth: '1995-05-10', mobileNumber: '' }} onSave={save} onPrevious={vi.fn()} />)
  expect(screen.getByLabelText(/bride legal name/i)).toHaveValue('Anita')
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/bride mobile number/i), '123')
  await user.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(await screen.findByText(/10 digits/i)).toBeVisible()
  expect(save).not.toHaveBeenCalled()
})
