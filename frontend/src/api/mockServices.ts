import type { Services, SessionState } from './services'

export type MockScenario = 'dashboard-action-required' | 'dashboard-empty'

export function createMockServices(scenario: MockScenario = 'dashboard-action-required'): Services {
  let session: SessionState = { kind: 'anonymous' }
  let challenge = ''

  return {
    authentication: {
      async getSession() { return session },
      async requestOtp({ mobileNumber }) {
        challenge = crypto.randomUUID()
        return { challengeRef: challenge, maskedDestination: `******${mobileNumber.slice(-4)}` }
      },
      async verifyOtp({ challengeRef, otp }) {
        if (challengeRef !== challenge || otp !== '123456') throw { status: 400 }
        session = { kind: 'citizen', citizenDisplayName: 'Anjali' }
      },
      async logout() { session = { kind: 'anonymous' } },
    },
    dashboard: {
      async getDashboard() {
        if (scenario === 'dashboard-empty') return { applications: [] }
        return { applications: [
          { applicationId: 'draft-2', applicationNumber: 'TS-MRG-2026-000002', applicationType: 'Marriage registration', partyNames: 'Anjali & Ravi', status: 'correction-required', lastUpdatedAt: '2026-08-09T09:30:00Z', nextAction: 'correct' },
          { applicationId: 'draft-1', applicationNumber: 'TS-MRG-2026-000001', applicationType: 'Marriage registration', partyNames: 'Meera & Arjun', status: 'submitted', lastUpdatedAt: '2026-08-08T12:00:00Z', nextAction: 'wait' },
        ] }
      },
    },
  }
}
