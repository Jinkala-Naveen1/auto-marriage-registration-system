import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { ApplicationDetailsStep } from './ApplicationDetailsStep'

test('application step validates required office data and saves entered values', async () => {
  const save = vi.fn(async () => undefined)
  render(<ApplicationDetailsStep value={{ applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: '', registrationOffice: '' }} onSave={save} />)
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(await screen.findAllByText(/required/i)).toHaveLength(2)
  await user.type(screen.getByLabelText(/jurisdiction/i), 'Telangana')
  await user.type(screen.getByLabelText(/registration office/i), 'Hyderabad Central')
  await user.click(screen.getByRole('button', { name: /save and continue/i }))
  expect(save).toHaveBeenCalledWith(expect.objectContaining({ jurisdiction: 'Telangana', registrationOffice: 'Hyderabad Central' }))
})
