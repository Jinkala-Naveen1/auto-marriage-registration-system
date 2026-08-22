export type SessionState =
  | { kind: 'anonymous' }
  | { kind: 'citizen'; citizenDisplayName?: string }
  | { kind: 'forbidden-role' }

export type ApplicationStatus = 'draft' | 'submitted' | 'correction-required' | 'approved' | 'completed' | 'unknown'
export type NextAction = 'continue' | 'wait' | 'correct' | 'view-certificate' | 'unknown'

export type CitizenApplicationSummary = {
  applicationId: string
  applicationNumber: string
  applicationType: string
  partyNames?: string
  status: ApplicationStatus
  lastUpdatedAt: string
  nextAction: NextAction
  currentStep?: import('./applicationModels').WizardStep
}

export interface AuthenticationService {
  getSession(signal?: AbortSignal): Promise<SessionState>
  requestOtp(command: { mobileNumber: string }, signal?: AbortSignal): Promise<{ challengeRef: string; maskedDestination: string }>
  verifyOtp(command: { challengeRef: string; otp: string }, signal?: AbortSignal): Promise<void>
  logout(signal?: AbortSignal): Promise<void>
}

export interface CitizenDashboardService {
  getDashboard(signal?: AbortSignal): Promise<{ applications: CitizenApplicationSummary[] }>
}

export type Services = {
  authentication: AuthenticationService
  dashboard: CitizenDashboardService
  applications?: ApplicationService
}
import type { ApplicationService } from './applicationModels'
