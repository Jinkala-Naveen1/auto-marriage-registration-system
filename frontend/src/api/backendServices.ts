import type { createApiClient } from './http/apiClient'
import { apiClient, throwBackendError } from './http/apiClient'
import { mapApplicationSummary, mapSession } from './backendMappers'
import type { Services } from './services'

type ApiClient = ReturnType<typeof createApiClient>

async function execute<T>(operation: () => Promise<T>): Promise<T> {
  try {
    return await operation()
  } catch (cause) {
    throwBackendError(undefined, undefined, cause)
  }
}

export function createBackendServices(client: ApiClient = apiClient): Services {
  return {
    authentication: {
      async getSession(signal) {
        const result = await execute(() => client.GET('/api/auth/session', { signal }))
        if (result.response.status === 401) return { kind: 'anonymous' }
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapSession(result.data)
      },
      async requestOtp(command, signal) {
        const result = await execute(() => client.POST('/api/auth/otp-challenges', {
          body: { mobileNumber: command.mobileNumber, clientType: 'WEB' }, signal,
        }))
        if (result.error || !result.data?.challengeRef) throwBackendError(result.response, result.error)
        return {
          challengeRef: result.data.challengeRef,
          maskedDestination: result.data.maskedDestination ?? '',
        }
      },
      async verifyOtp(command, signal) {
        const result = await execute(() => client.POST('/api/auth/otp-challenges/{challengeRef}/verify', {
          params: { path: { challengeRef: command.challengeRef } }, body: { otp: command.otp }, signal,
        }))
        if (result.error || !result.response.ok) throwBackendError(result.response, result.error)
      },
      async logout(signal) {
        const result = await execute(() => client.POST('/api/auth/logout', { signal }))
        if (result.error || !result.response.ok) throwBackendError(result.response, result.error)
      },
    },
    dashboard: {
      async getDashboard(signal) {
        const result = await execute(() => client.GET('/api/applications/mine', { signal }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return { applications: result.data.map(mapApplicationSummary) }
      },
    },
  }
}
