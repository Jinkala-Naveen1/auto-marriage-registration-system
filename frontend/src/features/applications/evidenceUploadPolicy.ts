import type { EvidenceType } from '../../api/applicationModels'

export const ACCEPTED_TYPES = ['application/pdf', 'image/jpeg', 'image/png']
export const MAXIMUM_BYTES = 10 * 1024 * 1024

export const EVIDENCE_LABEL_KEYS: Record<EvidenceType, string> = {
  BRIDE_IDENTITY: 'brideIdentity', GROOM_IDENTITY: 'groomIdentity',
  BRIDE_AGE_PROOF: 'brideAgeProof', GROOM_AGE_PROOF: 'groomAgeProof',
  ADDRESS_PROOF: 'addressProof', MARRIAGE_EVIDENCE: 'marriageEvidence',
}
