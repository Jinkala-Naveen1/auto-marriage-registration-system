export type FrontendServiceErrorKind = 'validation' | 'unauthenticated' | 'forbidden' | 'rate-limited' | 'network' | 'timeout' | 'server' | 'unknown'
export type FrontendServiceError = { kind: FrontendServiceErrorKind; correlationId?: string; reason?: 'csrf' | 'otp-expired' | 'otp-attempts-exceeded' }

type ErrorInput = { status?: number; code?: string; correlationId?: string; body?: unknown; network?: boolean; timeout?: boolean }

export function normalizeServiceError(input: ErrorInput): FrontendServiceError {
  const kind: FrontendServiceErrorKind = input.timeout
    ? 'timeout'
    : input.network
      ? 'network'
      : input.status === 400 || input.status === 422
        ? 'validation'
        : input.status === 401
    ? 'unauthenticated'
    : input.status === 403
      ? 'forbidden'
      : input.status === 429
        ? 'rate-limited'
        : input.status && input.status >= 500
          ? 'server'
          : 'unknown'
  const safeId = input.correlationId?.match(/^[A-Za-z0-9_.:-]{1,64}$/)?.[0]
  const reason = input.status === 403 && input.code === 'CSRF_VALIDATION_FAILED'
    ? 'csrf'
    : input.code === 'OTP_CHALLENGE_EXPIRED'
      ? 'otp-expired'
      : input.code === 'OTP_ATTEMPTS_EXCEEDED'
        ? 'otp-attempts-exceeded'
        : undefined
  return { kind, ...(safeId ? { correlationId: safeId } : {}), ...(reason ? { reason } : {}) }
}
