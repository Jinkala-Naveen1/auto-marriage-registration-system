import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { BackendServiceError } from '../../api/http/apiClient'
import type { Services } from '../../api/services'
import { AppProviders } from '../../app/providers/AppProviders'
import { LoginPage } from './LoginPage'
import { VerifyOtpPage } from './VerifyOtpPage'

function services(authentication: Partial<Services['authentication']>): Services {
  return {
    authentication: {
      getSession: async () => ({ kind: 'anonymous' }), requestOtp: vi.fn(), verifyOtp: vi.fn(), logout: vi.fn(),
      ...authentication,
    },
    dashboard: { getDashboard: async () => ({ applications: [] }) },
  }
}

test('login presents a recoverable rate-limit error', async () => {
  const requestOtp = vi.fn().mockRejectedValue(new BackendServiceError({ status: 429, code: 'RATE_LIMITED' }))
  render(<AppProviders><MemoryRouter><LoginPage services={services({ requestOtp })} /></MemoryRouter></AppProviders>)
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/mobile number/i), '9876543210')
  await user.click(screen.getByRole('button', { name: /send otp/i }))
  expect(await screen.findByText(/too many requests/i)).toBeInTheDocument()
})

test('verification presents the safe invalid OTP message', async () => {
  const verifyOtp = vi.fn().mockRejectedValue(new BackendServiceError({ status: 401, code: 'OTP_INVALID' }))
  render(<AppProviders><MemoryRouter initialEntries={[{ pathname: '/verify-otp', state: { challengeRef: 'ref', maskedDestination: '******3210' } }]}>
    <Routes><Route path="verify-otp" element={<VerifyOtpPage services={services({ verifyOtp })} onAuthenticated={vi.fn()} />} /></Routes>
  </MemoryRouter></AppProviders>)
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/one-time password/i), '111111')
  await user.click(screen.getByRole('button', { name: /verify and continue/i }))
  expect(await screen.findByText(/one-time password is incorrect/i)).toBeInTheDocument()
})

test.each([
  ['OTP_CHALLENGE_EXPIRED', /verification code expired/i],
  ['OTP_ATTEMPTS_EXCEEDED', /too many incorrect attempts/i],
])('verification recovery returns %s challenges to login', async (code, message) => {
  const verifyOtp = vi.fn().mockRejectedValue(new BackendServiceError({ status: 401, code }))
  render(<AppProviders><MemoryRouter initialEntries={[{ pathname: '/verify-otp', state: { challengeRef: 'ref', maskedDestination: '******3210' } }]}>
    <Routes>
      <Route path="verify-otp" element={<VerifyOtpPage services={services({ verifyOtp })} onAuthenticated={vi.fn()} />} />
      <Route path="login" element={<LoginPage services={services({ verifyOtp })} />} />
    </Routes>
  </MemoryRouter></AppProviders>)
  const user = userEvent.setup()
  await user.type(screen.getByLabelText(/one-time password/i), '111111')
  await user.click(screen.getByRole('button', { name: /verify and continue/i }))
  expect(await screen.findByRole('heading', { name: /^citizen login$/i })).toBeInTheDocument()
  expect(screen.getByText(message)).toBeInTheDocument()
})
