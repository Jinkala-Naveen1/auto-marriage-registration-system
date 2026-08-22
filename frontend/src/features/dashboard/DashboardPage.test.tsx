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

test('renders every application status and next action without misleading fallbacks', async () => {
  const statuses = ['draft', 'submitted', 'correction-required', 'approved', 'completed', 'unknown'] as const
  const actions = ['continue', 'wait', 'correct', 'view-certificate', 'wait', 'unknown'] as const
  renderDashboard({
    authentication: {} as Services['authentication'],
    dashboard: { getDashboard: async () => ({ applications: statuses.map((status, index) => ({
      applicationId: `id-${index}`, applicationNumber: `MAR-${index}`, applicationType: 'Marriage registration',
      status, lastUpdatedAt: '2026-08-22T09:00:00Z', nextAction: actions[index],
    })) }) },
  })
  for (const text of ['Draft', 'Under registrar review', 'Correction required', 'Approved', 'Completed', 'Status unavailable']) {
    expect(await screen.findByText(text)).toBeInTheDocument()
  }
  for (const text of ['Continue editing', 'No action needed', 'Correct requested details', 'View certificate', 'Next action unavailable']) {
    expect(screen.getAllByText(text).length).toBeGreaterThan(0)
  }
})

test('links editable applications back to their saved wizard', async () => {
  renderDashboard({
    authentication: {} as Services['authentication'],
    dashboard: { getDashboard: async () => ({ applications: [{
      applicationId: 'draft-42', applicationNumber: 'MAR-42', applicationType: 'Marriage registration',
      status: 'draft', lastUpdatedAt: '2026-08-22T09:00:00Z', nextAction: 'continue', currentStep: 'witnesses',
    }] }) },
  })
  await waitFor(() => expect(screen.getAllByRole('link', { name: 'Continue editing' }).some((link) =>
    link.getAttribute('href') === '/citizen/applications/draft-42/edit/witnesses')).toBe(true))
})

test('empty dashboard invites the citizen to start an application', async () => {
  renderDashboard({
    authentication: {} as Services['authentication'],
    dashboard: { getDashboard: async () => ({ applications: [] }) },
  })
  expect(await screen.findByText(/you have no applications yet/i)).toBeInTheDocument()
})
