export type FrontendServiceErrorKind = 'validation' | 'unauthenticated' | 'forbidden' | 'rate-limited' | 'network' | 'timeout' | 'server' | 'unknown'
export type FrontendServiceError = { kind: FrontendServiceErrorKind; correlationId?: string }

type ErrorInput = { status?: number; correlationId?: string; body?: unknown }

export function normalizeServiceError(input: ErrorInput): FrontendServiceError {
  const kind: FrontendServiceErrorKind = input.status === 401
    ? 'unauthenticated'
    : input.status === 403
      ? 'forbidden'
      : input.status === 429
        ? 'rate-limited'
        : input.status && input.status >= 500
          ? 'server'
          : 'unknown'
  const safeId = input.correlationId?.match(/^[A-Za-z0-9_-]{1,64}$/)?.[0]
  return safeId ? { kind, correlationId: safeId } : { kind }
}
