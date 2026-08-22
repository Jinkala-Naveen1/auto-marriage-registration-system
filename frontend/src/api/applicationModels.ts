import type { components } from './generated/schema'

export const WIZARD_STEPS = ['application', 'bride', 'groom', 'marriage', 'witnesses', 'review'] as const
export type WizardStep = typeof WIZARD_STEPS[number]
export const EVIDENCE_TYPES = [
  'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'BRIDE_AGE_PROOF',
  'GROOM_AGE_PROOF', 'ADDRESS_PROOF', 'MARRIAGE_EVIDENCE',
] as const
export type EvidenceType = typeof EVIDENCE_TYPES[number]
export type CitizenDraft = components['schemas']['ApplicationDraft']

export type CitizenApplication = {
  id: string
  applicationNumber: string
  status: string
  draft: CitizenDraft
  version: number
  updatedAt: string
}

export type EvidenceItem = {
  type: EvidenceType
  originalFilename: string
  reference: string
  status: 'PROVIDED' | 'ACCEPTED' | 'CORRECTION_REQUIRED'
  registrarNote?: string
  version: number
  createdAt: string
  updatedAt: string
}

export type CitizenTimelineItem = {
  eventType: 'APPLICATION_CREATED' | 'APPLICATION_SUBMITTED' | 'CORRECTION_REQUESTED' | 'APPLICATION_APPROVED' | 'APPLICATION_REJECTED' | 'STATUS_UPDATED'
  occurredAt: string
  actorCategory: 'CITIZEN' | 'REGISTRAR'
}

export type CitizenApplicationStatus = {
  applicationNumber: string
  status: string
  nextAction: string
  timeline: CitizenTimelineItem[]
}

export interface ApplicationService {
  createDraft(draft: CitizenDraft, signal?: AbortSignal): Promise<CitizenApplication>
  getDraft(id: string, signal?: AbortSignal): Promise<CitizenApplication>
  getStatus(id: string, signal?: AbortSignal): Promise<CitizenApplicationStatus>
  updateDraft(id: string, version: number, draft: CitizenDraft, signal?: AbortSignal): Promise<CitizenApplication>
  listEvidence(id: string, signal?: AbortSignal): Promise<EvidenceItem[]>
  provideEvidence(id: string, type: EvidenceType, originalFilename: string,
    expectedVersion: number, signal?: AbortSignal): Promise<EvidenceItem>
  acceptDeclarations(id: string, signal?: AbortSignal): Promise<void>
  submit(id: string, version: number, idempotencyKey: string, signal?: AbortSignal): Promise<CitizenApplication>
}

export function emptyDraftFixture(): CitizenDraft {
  return {
    schemaVersion: 1,
    application: { applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: '', registrationOffice: '' },
    bride: { legalName: '' }, groom: { legalName: '' },
    marriage: { marriageDate: '', place: '', venue: '', category: '', jurisdiction: '' },
    witnesses: [], progress: { currentStep: 'APPLICATION', completedSections: [] },
  }
}
