import type { components } from './generated/schema'
import type { ApplicationStatus, CitizenApplicationSummary, NextAction, SessionState } from './services'
import { BackendServiceError } from './http/apiClient'

type SessionResponse = components['schemas']['SessionResponse']
type ApplicationSummary = components['schemas']['ApplicationSummary']

export function mapSession(session: SessionResponse): SessionState {
  return session.role === 'CITIZEN' ? { kind: 'citizen' } : { kind: 'forbidden-role' }
}

function mapStatus(status?: string): ApplicationStatus {
  switch (status) {
    case 'DRAFT': return 'draft'
    case 'SUBMITTED': return 'submitted'
    case 'CORRECTION_REQUESTED': return 'correction-required'
    case 'APPROVED': return 'approved'
    case 'COMPLETED': return 'completed'
    default: return 'unknown'
  }
}

function mapNextAction(nextAction: string | undefined, status: ApplicationStatus): NextAction {
  if (nextAction === 'CONTINUE_EDITING') return status === 'correction-required' ? 'correct' : 'continue'
  if (nextAction === 'VIEW_CERTIFICATE') return 'view-certificate'
  if (nextAction === 'AWAIT_REVIEW' || nextAction === 'NONE') return 'wait'
  return 'unknown'
}

function mapCurrentStep(step?: string): CitizenApplicationSummary['currentStep'] {
  switch (step) {
    case 'APPLICATION': return 'application'
    case 'BRIDE': return 'bride'
    case 'GROOM': return 'groom'
    case 'MARRIAGE': return 'marriage'
    case 'WITNESSES': return 'witnesses'
    case 'REVIEW': return 'review'
    default: return undefined
  }
}

export function mapApplicationSummary(summary: ApplicationSummary): CitizenApplicationSummary {
  if (!summary.id || !summary.applicationNumber || !summary.updatedAt
      || Number.isNaN(Date.parse(summary.updatedAt))) {
    throw new BackendServiceError({ code: 'INVALID_BACKEND_RESPONSE' })
  }
  const status = mapStatus(summary.status)
  const partyNames = [summary.brideName, summary.groomName].filter(Boolean).join(' & ') || undefined
  return {
    applicationId: summary.id,
    applicationNumber: summary.applicationNumber,
    applicationType: 'Marriage registration',
    ...(partyNames ? { partyNames } : {}),
    status,
    lastUpdatedAt: summary.updatedAt,
    nextAction: mapNextAction(summary.nextAction, status),
    ...(mapCurrentStep(summary.currentStep) ? { currentStep: mapCurrentStep(summary.currentStep) } : {}),
  }
}
