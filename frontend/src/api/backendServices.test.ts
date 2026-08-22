import { describe, expect, test, vi } from 'vitest'
import { createBackendServices } from './backendServices'
import { createApiClient } from './http/apiClient'

function servicesWith(fetcher: typeof fetch) {
  return createBackendServices(createApiClient({ fetcher, baseUrl: 'http://localhost', cookieSource: () => '' }))
}

describe('backend services', () => {
  test('uses the canonical WEB OTP endpoints', async () => {
    const paths: string[] = []
    const fetcher = vi.fn<typeof fetch>(async (input) => {
      const request = input as Request
      paths.push(new URL(request.url).pathname)
      if (paths.length === 1) {
        expect(await request.json()).toEqual({ mobileNumber: '9876543210', clientType: 'WEB' })
        return Response.json({ challengeRef: '00000000-0000-0000-0000-000000000001', maskedDestination: '******3210' })
      }
      expect(await request.json()).toEqual({ otp: '123456' })
      return Response.json({ role: 'CITIZEN', clientType: 'WEB' })
    })
    const services = servicesWith(fetcher)

    const challenge = await services.authentication.requestOtp({ mobileNumber: '9876543210' })
    await services.authentication.verifyOtp({ challengeRef: challenge.challengeRef, otp: '123456' })

    expect(paths).toEqual([
      '/api/auth/otp-challenges',
      '/api/auth/otp-challenges/00000000-0000-0000-0000-000000000001/verify',
    ])
    expect(paths).not.toContain('/api/auth/request-otp')
    expect(paths).not.toContain('/api/auth/verify-otp')
  })

  test('maps an unauthenticated session without throwing', async () => {
    const services = servicesWith(vi.fn<typeof fetch>(async () => Response.json(
      { code: 'AUTHENTICATION_REQUIRED', message: 'required', errors: [] }, { status: 401 },
    )))
    await expect(services.authentication.getSession()).resolves.toEqual({ kind: 'anonymous' })
  })

  test('loads and maps citizen summaries', async () => {
    const services = servicesWith(vi.fn<typeof fetch>(async () => Response.json([{
      id: 'id', applicationNumber: 'MAR-1', status: 'SUBMITTED', brideName: 'A', groomName: 'B',
      updatedAt: '2026-08-22T09:00:00Z', nextAction: 'AWAIT_REVIEW', version: 1,
    }])))
    await expect(services.dashboard.getDashboard()).resolves.toEqual({ applications: [{
      applicationId: 'id', applicationNumber: 'MAR-1', applicationType: 'Marriage registration', partyNames: 'A & B',
      status: 'submitted', lastUpdatedAt: '2026-08-22T09:00:00Z', nextAction: 'wait',
    }] })
  })

  test('preserves structured transport failures', async () => {
    const services = servicesWith(vi.fn<typeof fetch>(async () => Response.json(
      { code: 'RATE_LIMITED', message: 'later', errors: [] }, { status: 429 },
    )))
    await expect(services.authentication.requestOtp({ mobileNumber: '9876543210' }))
      .rejects.toMatchObject({ status: 429, code: 'RATE_LIMITED' })
  })

  test('converts a rejected browser fetch into a safe network error', async () => {
    const services = servicesWith(vi.fn<typeof fetch>(async () => { throw new TypeError('secret network detail') }))
    await expect(services.authentication.requestOtp({ mobileNumber: '9876543210' }))
      .rejects.toMatchObject({ network: true })
    await expect(services.dashboard.getDashboard()).rejects.toMatchObject({ network: true })
  })

  test('rejects malformed successful dashboard data safely', async () => {
    const services = servicesWith(vi.fn<typeof fetch>(async () => Response.json([{
      applicationNumber: 'MAR-1', status: 'SUBMITTED', updatedAt: 'not-a-date', nextAction: 'AWAIT_REVIEW',
    }])))
    await expect(services.dashboard.getDashboard()).rejects.toMatchObject({ code: 'INVALID_BACKEND_RESPONSE' })
  })

  test('owns a request deadline and exposes safe timeout recovery', async () => {
    vi.useFakeTimers()
    const fetcher = vi.fn<typeof fetch>((input) => new Promise((_resolve, reject) => {
      const signal = (input as Request).signal
      signal.addEventListener('abort', () => reject(signal.reason), { once: true })
    }))
    const services = createBackendServices(createApiClient({
      fetcher, baseUrl: 'http://localhost', cookieSource: () => '', timeoutMs: 25,
    }))

    const request = services.dashboard.getDashboard()
    const expectation = expect(request).rejects.toMatchObject({ timeout: true, network: false })
    await vi.advanceTimersByTimeAsync(25)

    await expectation
    vi.useRealTimers()
  })
})
