import { expect, test } from 'vitest'
import { createMockServices } from './mockServices'

test('establishes an opaque citizen session and returns action-first dashboard data', async () => {
  const services = createMockServices('dashboard-action-required')
  const challenge = await services.authentication.requestOtp({ mobileNumber: '9876543210' })
  expect(challenge.maskedDestination).toBe('******3210')
  await services.authentication.verifyOtp({ challengeRef: challenge.challengeRef, otp: '123456' })
  expect(await services.authentication.getSession()).toEqual({ kind: 'citizen', citizenDisplayName: 'Anjali' })
  const dashboard = await services.dashboard.getDashboard()
  expect(dashboard.applications[0]?.status).toBe('correction-required')
  expect(JSON.stringify(services)).not.toContain('9876543210')
})
