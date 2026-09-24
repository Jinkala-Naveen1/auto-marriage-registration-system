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
      async uploadEvidence() {},
      async acceptDeclarations() {}, async submit() { return { ...draft, status: 'SUBMITTED' } },
      async getLatestSubmission() { return submissionSnapshot },
      async getSubmission() { return submissionSnapshot },
      async getSubmissionDocument() {
        return { blob: new Blob(['demo'], { type: 'application/pdf' }), filename: 'document.pdf', mediaType: 'application/pdf' }
      },
      async getExtraction(_applicationId, type) {
        return mockExtraction(type)
      },
    },
  }
}

function mockExtraction(type: import('./applicationModels').EvidenceType): import('./applicationModels').DocumentExtraction {
  if (type === 'BRIDE_IDENTITY' || type === 'GROOM_IDENTITY') {
    return {
      processingStatus: 'OCR_COMPLETE',
      fields: {
        legalName: type === 'BRIDE_IDENTITY' ? 'Anjali Rao' : 'Ravi Kumar',
        dateOfBirth: type === 'BRIDE_IDENTITY' ? '1996-04-12' : '1994-01-22',
        identityValue: type === 'BRIDE_IDENTITY' ? '123456789012' : '987654321098',
        addressLine1: '12 Lake View Road', city: 'Hyderabad', state: 'Telangana', postalCode: '500001',
        marriageDate: null, venue: null, place: null,
      },
    }
  }
  if (type === 'MARRIAGE_EVIDENCE') {
    return {
      processingStatus: 'OCR_COMPLETE',
      fields: {
        legalName: null, dateOfBirth: null, identityValue: null, addressLine1: null, city: null,
        state: null, postalCode: null, marriageDate: '2026-08-01', venue: 'Community Hall', place: 'Hyderabad',
      },
    }
  }
  return { processingStatus: 'STORED', fields: null }
}

const submissionSnapshot: import('./applicationModels').SubmissionSnapshot = {
  applicationId: '00000000-0000-0000-0000-000000000042',
  applicationNumber: 'TS-MRG-2026-000042',
  status: 'SUBMITTED',
  submissionNumber: 2,
  submittedAt: '2026-08-22T10:00:00Z',
  draft: {
    schemaVersion: 1,
    application: { applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: 'Telangana', registrationOffice: 'Hyderabad Central' },
    bride: { legalName: 'Anjali Rao', dateOfBirth: '1996-04-12', mobileNumber: '9876543210', identity: { type: 'AADHAAR', value: '123456789012' }, address: { line1: '12 Lake View Road', city: 'Hyderabad', state: 'Telangana', postalCode: '500001' } },
    groom: { legalName: 'Ravi Kumar', dateOfBirth: '1994-01-22', mobileNumber: '9876543211', identity: { type: 'AADHAAR', value: '987654321098' }, address: { line1: '45 Park Street', city: 'Hyderabad', state: 'Telangana', postalCode: '500002' } },
    marriage: { marriageDate: '2026-08-01', place: 'Hyderabad', venue: 'Community Hall', category: 'CIVIL', jurisdiction: 'Telangana' },
    witnesses: [
      { id: '00000000-0000-0000-0000-000000000011', legalName: 'Sita Devi', mobileNumber: '9876543212' },
      { id: '00000000-0000-0000-0000-000000000012', legalName: 'Arjun Reddy', mobileNumber: '9876543213' },
    ],
    progress: { currentStep: 'REVIEW', completedSections: ['APPLICATION', 'BRIDE', 'GROOM', 'MARRIAGE', 'WITNESSES'] },
  },
  acceptedDeclarations: ['INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT'],
  documents: [
    { type: 'BRIDE_IDENTITY', originalFilename: 'bride_identity.pdf', detectedMediaType: 'application/pdf', sizeBytes: 245_760, status: 'ACCEPTED' },
    { type: 'GROOM_IDENTITY', originalFilename: 'groom_identity.jpg', detectedMediaType: 'image/jpeg', sizeBytes: 189_440, status: 'ACCEPTED' },
    { type: 'BRIDE_AGE_PROOF', originalFilename: 'bride_age_proof.pdf', detectedMediaType: 'application/pdf', sizeBytes: 98_304, status: 'PROVIDED' },
    { type: 'GROOM_AGE_PROOF', originalFilename: 'groom_age_proof.pdf', detectedMediaType: 'application/pdf', sizeBytes: 102_400, status: 'PROVIDED' },
    { type: 'ADDRESS_PROOF', originalFilename: 'address_proof.jpg', detectedMediaType: 'image/jpeg', sizeBytes: 512_000, status: 'CORRECTION_REQUIRED', registrarNote: 'Address on the document does not match the application.' },
    { type: 'MARRIAGE_EVIDENCE', originalFilename: 'marriage_evidence.pdf', detectedMediaType: 'application/pdf', sizeBytes: 1_048_576, status: 'ACCEPTED' },
  ],
  availableVersions: [
    { submissionNumber: 2, submittedAt: '2026-08-22T10:00:00Z' },
    { submissionNumber: 1, submittedAt: '2026-08-15T09:30:00Z' },
  ],
}
