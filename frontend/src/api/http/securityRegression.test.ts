import { describe, expect, test, vi } from 'vitest'
import { BackendServiceError, createApiClient, throwBackendError } from './apiClient'

const productionSources = import.meta.glob('../../**/*.{ts,tsx}', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>

describe('browser authentication security regression', () => {
  test('unsafe authenticated requests include credentials but never invent CSRF', async () => {
    const requests: Request[] = []
    const fetcher = vi.fn(async (input: RequestInfo | URL) => {
      requests.push(input as Request)
      return new Response(null, { status: 204 })
    })
    const client = createApiClient({ fetcher, cookieSource: () => '', baseUrl: 'http://localhost' })

    await client.POST('/api/auth/logout')

    expect(requests[0].credentials).toBe('include')
    expect(requests[0].headers.has('X-CSRF-Token')).toBe(false)
  })

  test('unsafe authenticated requests mirror only the readable CSRF cookie', async () => {
    const fetcher = vi.fn(async (input: RequestInfo | URL) => {
      const request = input as Request
      expect(request.headers.get('X-CSRF-Token')).toBe('matching-value')
      expect(request.headers.get('Authorization')).toBeNull()
      return new Response(null, { status: 204 })
    })
    const client = createApiClient({
      fetcher,
      cookieSource: () => 'AMRS_SESSION=unreadable-to-js; AMRS_CSRF=matching-value',
      baseUrl: 'http://localhost',
    })

    await client.POST('/api/auth/logout')
    expect(fetcher).toHaveBeenCalledOnce()
  })

  test('frontend production source stores only locale preference in Web Storage', () => {
    const storageReferences = Object.entries(productionSources).flatMap(([path, source]) =>
      path.includes('.test.') ? [] : source.split(/\r?\n/).flatMap((line, index) =>
        /(?:local|session)Storage/.test(line)
          ? [`${path}:${index + 1}:${line.trim()}`]
          : [],
      ),
    )

    expect(storageReferences).not.toEqual([])
    expect(storageReferences.every((reference) =>
      reference.includes('/i18n/index.ts:') && reference.includes("'locale'"),
    )).toBe(true)
  })

  test('backend failures cannot expose OTP, cookie, CSRF, or authorization values', () => {
    let failure: unknown
    try {
      throwBackendError(
        new Response(null, {
          status: 403,
          headers: { 'X-Correlation-ID': 'SAFE-123', Authorization: 'Bearer session-secret' },
        }),
        {
          code: 'CSRF_VALIDATION_FAILED',
          message: 'otp=123456 AMRS_SESSION=session-secret AMRS_CSRF=csrf-secret',
          errors: [{ field: 'authorization', message: 'Bearer session-secret' }],
        },
      )
    } catch (error) {
      failure = error
    }

    expect(failure).toBeInstanceOf(BackendServiceError)
    expect(JSON.stringify(failure)).not.toMatch(/123456|session-secret|csrf-secret|Bearer/i)
  })
})
