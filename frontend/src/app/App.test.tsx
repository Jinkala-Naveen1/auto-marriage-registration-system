import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { App } from './App'
import { createMockServices } from '../api/mockServices'

beforeEach(() => {
  window.history.pushState({}, '', '/')
  window.localStorage.clear()
})

test('completes the mocked citizen journey and opens the coming-soon boundary', async () => {
  const user = userEvent.setup()
  render(<App services={createMockServices()} />)
  expect(screen.getByRole('heading', { name: /^marriage registration services$/i })).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: /citizen login/i }))
  await user.type(await screen.findByLabelText(/mobile number/i), '9876543210')
  await user.click(screen.getByRole('button', { name: /send otp/i }))
  await user.type(await screen.findByLabelText(/one-time password/i), '123456')
  await user.click(screen.getByRole('button', { name: /verify and continue/i }))
  expect(await screen.findByRole('heading', { name: /citizen dashboard/i })).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /log out/i }))
  expect(await screen.findByRole('heading', { name: /^citizen login$/i })).toBeInTheDocument()
  window.history.pushState({}, '', '/')
  window.dispatchEvent(new PopStateEvent('popstate'))
  await user.click(await screen.findByRole('link', { name: /citizen login/i }))
  await user.type(await screen.findByLabelText(/mobile number/i), '9876543210')
  await user.click(screen.getByRole('button', { name: /send otp/i }))
  await user.type(await screen.findByLabelText(/one-time password/i), '123456')
  await user.click(screen.getByRole('button', { name: /verify and continue/i }))
  expect(await screen.findByRole('heading', { name: /citizen dashboard/i })).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: /start new application/i }))
  expect(await screen.findByRole('heading', { name: /applications are coming soon/i })).toBeInTheDocument()
})

test('switches delivered content to Telugu', async () => {
  const user = userEvent.setup()
  render(<App services={createMockServices()} />)
  await user.click(screen.getByRole('button', { name: /తెలుగు/i }))
  expect(screen.getByRole('heading', { name: /వివాహ నమోదు సేవలు/i })).toBeInTheDocument()
})
