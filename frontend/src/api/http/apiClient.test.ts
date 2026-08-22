import { describe, expect, test, vi } from 'vitest'
import { BackendServiceError, createApiClient, throwBackendError } from './apiClient'

describe('createApiClient', () => {
  test('includes browser credentials and CSRF for authenticated unsafe requests', async () => {
    const fetcher = vi.fn(async (input: RequestInfo | URL) => {
      const request = input as Request
      expect(request.credentials).toBe('include')
      expect(request.headers.get('X-CSRF-Token')).toBe('csrf-value')
      return new Response(null, { status: 204 })
    })
    const client = createApiClient({ fetcher, cookieSource: () => 'AMRS_CSRF=csrf-value', baseUrl: 'http://localhost' })

    await client.POST('/api/auth/logout')

    expect(fetcher).toHaveBeenCalledOnce()
  })

  test('keeps public OTP requests exempt from CSRF', async () => {
    const fetcher = vi.fn(async (input: RequestInfo | URL) => {
      const request = input as Request
      expect(request.headers.has('X-CSRF-Token')).toBe(false)
      return Response.json({ challengeRef: '00000000-0000-0000-0000-000000000001' })
    })
    const client = createApiClient({ fetcher, cookieSource: () => 'AMRS_CSRF=csrf-value', baseUrl: 'http://localhost' })

    await client.POST('/api/auth/otp-challenges', { body: { mobileNumber: '9876543210', clientType: 'WEB' } })

    expect(fetcher).toHaveBeenCalledOnce()
  })

  test('forwards AbortSignal to the browser request', async () => {
    const controller = new AbortController()
    const fetcher = vi.fn(async (input: RequestInfo | URL) => {
      const request = input as Request
      controller.abort()
      expect(request.signal.aborted).toBe(true)
      return Response.json({})
    })
    const client = createApiClient({ fetcher, baseUrl: 'http://localhost' })

    await client.GET('/api/auth/session', { signal: controller.signal })
  })
})

describe('throwBackendError', () => {
  test('keeps only safe structured error metadata', () => {
    expect(() => throwBackendError(
      new Response(null, { status: 422, headers: { 'X-Correlation-ID': 'ABC-123' } }),
      { code: 'INVALID_DRAFT', message: 'otp=123456', errors: [{ code: 'REQUIRED', field: 'bride.name', message: 'secret' }] },
    )).toThrowError(BackendServiceError)

    try {
      throwBackendError(
        new Response(null, { status: 422, headers: { 'X-Correlation-ID': 'ABC-123' } }),
        { code: 'INVALID_DRAFT', message: 'otp=123456', errors: [{ code: 'REQUIRED', field: 'bride.name', message: 'secret' }] },
      )
    } catch (error) {
      expect(error).toMatchObject({ status: 422, code: 'INVALID_DRAFT', correlationId: 'ABC-123' })
      expect(JSON.stringify(error)).not.toContain('123456')
      expect(String(error)).not.toContain('secret')
    }
  })

  test('preserves AbortError identity', () => {
    const aborted = new DOMException('The operation was aborted', 'AbortError')
    expect(() => throwBackendError(undefined, undefined, aborted)).toThrow(aborted)
  })

  test('preserves safe indexed witness field paths', () => {
    try {
      throwBackendError(new Response(null, { status: 400 }), {
        code: 'SUBMISSION_NOT_READY', errors: [{ code: 'REQUIRED', field: 'witnesses[0].legalName' }],
      })
    } catch (error) {
      expect(error).toMatchObject({ validationErrors: [{ code: 'REQUIRED', field: 'witnesses[0].legalName' }] })
    }
  })

  test('drops unknown backend field tokens instead of exposing them', () => {
    try {
      throwBackendError(new Response(null, { status: 400 }), {
        code: 'SUBMISSION_NOT_READY', errors: [{ code: 'REQUIRED', field: 'otp-123456' }],
      })
    } catch (error) {
      expect(error).toMatchObject({ validationErrors: [{ code: 'REQUIRED', field: undefined }] })
      expect(JSON.stringify(error)).not.toContain('123456')
    }
  })
})
