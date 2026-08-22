import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, test, vi } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import type { ApplicationService } from '../../api/applicationModels'
import { ApplicationStatusPage } from './ApplicationStatusPage'

describe('citizen application status', () => {
  test('shows submission confirmation and the privacy-safe timeline', async () => {
    const applications = {
      getStatus: vi.fn(async () => ({
        applicationNumber: 'MAR-42', status: 'SUBMITTED', nextAction: 'AWAIT_REVIEW',
        timeline: [
          { eventType: 'APPLICATION_CREATED', occurredAt: '2026-08-22T09:00:00Z', actorCategory: 'CITIZEN' },
          { eventType: 'APPLICATION_SUBMITTED', occurredAt: '2026-08-22T10:00:00Z', actorCategory: 'CITIZEN' },
        ],
      })),
    } as unknown as ApplicationService

    render(<AppProviders><MemoryRouter initialEntries={[{
      pathname: '/citizen/applications/42/status', state: { submitted: true },
    }]}><ApplicationStatusPage applications={applications} applicationId="42" /></MemoryRouter></AppProviders>)

    expect(await screen.findByRole('alert')).toHaveTextContent(/submitted successfully/i)
    expect(await screen.findByRole('heading', { name: /application mar-42/i })).toBeVisible()
    expect(screen.getByText(/under registrar review/i)).toBeVisible()
    expect(screen.getByText(/application created/i)).toBeVisible()
    expect(screen.getByRole('heading', { name: /^application submitted$/i })).toBeVisible()
    expect(applications.getStatus).toHaveBeenCalledWith('42', expect.any(AbortSignal))
  })
})
