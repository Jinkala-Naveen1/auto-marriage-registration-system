import type { CitizenApplicationSummary } from '../../api/services'

type Input = CitizenApplicationSummary & Record<string, unknown>

export function mapDashboard(items: Input[]): CitizenApplicationSummary[] {
  return items.map(({ applicationId, applicationNumber, applicationType, partyNames, status, lastUpdatedAt, nextAction, currentStep }) => ({
    applicationId, applicationNumber, applicationType, partyNames, status, lastUpdatedAt, nextAction, currentStep,
  })).sort((a, b) => Number(b.nextAction === 'correct') - Number(a.nextAction === 'correct'))
}
