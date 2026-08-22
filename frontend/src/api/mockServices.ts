import type { Services, SessionState } from './services'
import { emptyDraftFixture } from './applicationModels'

export type MockScenario = 'dashboard-action-required' | 'dashboard-empty'

export function createMockServices(scenario: MockScenario = 'dashboard-action-required'): Services {
  let session: SessionState = { kind: 'anonymous' }
  let challenge = ''
  const draft = {
    id: '00000000-0000-0000-0000-000000000042', applicationNumber: 'TS-MRG-2026-000042',
    status: 'DRAFT', draft: emptyDraftFixture(), version: 1, updatedAt: '2026-08-22T10:00:00Z',
  }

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
    applications: {
      async createDraft() { return draft }, async getDraft() { return draft },
      async getStatus() { return { applicationNumber: draft.applicationNumber, status: draft.status, nextAction: 'CONTINUE_EDITING', timeline: [] } },
      async updateDraft() { return draft }, async listEvidence() { return [] },
      async provideEvidence(_id, type, originalFilename) {
        return { type, originalFilename, reference: 'mock-reference', status: 'PROVIDED', version: 1,
          createdAt: draft.updatedAt, updatedAt: draft.updatedAt }
      },
      async acceptDeclarations() {}, async submit() { return { ...draft, status: 'SUBMITTED' } },
    },
  }
}
