import { expect, test } from 'vitest'
import { mapDashboard } from './dashboardMapper'

test('prioritizes action-required items and strips unknown fields', () => {
  const result = mapDashboard([
    { applicationId: '1', applicationNumber: 'TS-1', applicationType: 'Marriage', status: 'submitted', lastUpdatedAt: '2026-08-01T00:00:00Z', nextAction: 'wait', secret: 'remove' },
    { applicationId: '2', applicationNumber: 'TS-2', applicationType: 'Marriage', status: 'correction-required', lastUpdatedAt: '2026-08-02T00:00:00Z', nextAction: 'correct', secret: 'remove' },
  ])

  expect(result[0]?.applicationNumber).toBe('TS-2')
  expect(result[0]).not.toHaveProperty('secret')
})
