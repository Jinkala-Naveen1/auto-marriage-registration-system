import { describe, expect, test } from 'vitest'
import { normalizeServiceError } from './normalizeServiceError'

describe('normalizeServiceError', () => {
  test('keeps only an allow-listed correlation id', () => {
    expect(normalizeServiceError({ status: 500, correlationId: 'ABC-123_xyz' })).toEqual({
      kind: 'server',
      correlationId: 'ABC-123_xyz',
    })
  })

  test('drops raw bodies and unsafe correlation values', () => {
    const result = normalizeServiceError({ status: 401, correlationId: '<script>', body: 'otp=123456' })
    expect(result).toEqual({ kind: 'unauthenticated' })
    expect(JSON.stringify(result)).not.toContain('123456')
  })

  test.each([
    [{ status: 400 }, 'validation'],
    [{ status: 422 }, 'validation'],
    [{ status: 401 }, 'unauthenticated'],
    [{ status: 429 }, 'rate-limited'],
    [{ status: 503 }, 'server'],
    [{ network: true }, 'network'],
    [{ timeout: true }, 'timeout'],
  ] as const)('maps %o to %s', (input, kind) => {
    expect(normalizeServiceError(input)).toEqual({ kind })
  })

  test('keeps CSRF failure distinguishable without exposing raw details', () => {
    expect(normalizeServiceError({ status: 403, code: 'CSRF_VALIDATION_FAILED' })).toEqual({
      kind: 'forbidden',
      reason: 'csrf',
    })
  })
})
