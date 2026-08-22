import { MemoryRouter } from 'react-router-dom'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { BackendServiceError } from '../../api/http/apiClient'
import type { Services } from '../../api/services'
import { AppProviders } from '../../app/providers/AppProviders'
import { DashboardPage } from './DashboardPage'

function renderDashboard(services: Services, callbacks = { onLogout: vi.fn(async () => undefined), onUnauthenticated: vi.fn() }) {
  render(<AppProviders><MemoryRouter><DashboardPage services={services} {...callbacks} /></MemoryRouter></AppProviders>)
  return callbacks
}

test('dashboard authentication loss resets the session', async () => {
  const callbacks = renderDashboard({
    authentication: {} as Services['authentication'],
    dashboard: { getDashboard: async () => { throw new BackendServiceError({ status: 401 }) } },
  })
  await waitFor(() => expect(callbacks.onUnauthenticated).toHaveBeenCalledOnce())
})

test('logout failure remains visible and does not navigate', async () => {
  const callbacks = renderDashboard({
    authentication: {} as Services['authentication'],
    dashboard: { getDashboard: async () => ({ applications: [] }) },
  }, {
    onLogout: vi.fn(async () => { throw new BackendServiceError({ network: true }) }),
    onUnauthenticated: vi.fn(),
  })
  await userEvent.click(await screen.findByRole('button', { name: /log out/i }))
  expect(await screen.findByText(/check your connection/i)).toBeInTheDocument()
  expect(callbacks.onLogout).toHaveBeenCalledOnce()
})
