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
})
