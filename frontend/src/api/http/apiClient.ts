import createClient from 'openapi-fetch'
import type { paths } from '../generated/schema'
import { csrfHeader } from './csrf'

const PUBLIC_UNSAFE_PATHS = new Set([
  '/api/auth/otp-challenges',
  '/api/auth/otp-challenges/{challengeRef}/verify',
])

type SafeValidationError = { code?: string; field?: string }
type ErrorBody = { code?: unknown; errors?: unknown }

export class BackendServiceError extends Error {
  readonly status?: number
  readonly code?: string
  readonly correlationId?: string
  readonly validationErrors: SafeValidationError[]
  readonly network: boolean
  readonly timeout: boolean

  constructor(input: {
    status?: number
    code?: string
    correlationId?: string
    validationErrors?: SafeValidationError[]
    network?: boolean
    timeout?: boolean
  }) {
    super('Backend request failed')
    this.name = 'BackendServiceError'
    this.status = input.status
    this.code = input.code
    this.correlationId = input.correlationId
    this.validationErrors = input.validationErrors ?? []
    this.network = input.network ?? false
    this.timeout = input.timeout ?? false
  }
}

function safeToken(value: unknown, maximum = 64): string | undefined {
  return typeof value === 'string' && new RegExp(`^[A-Za-z0-9_.:-]{1,${maximum}}$`).test(value)
    ? value
    : undefined
}

function safeField(value: unknown): string | undefined {
  return typeof value === 'string' && /^[A-Za-z0-9_.:[\]-]{1,128}$/.test(value) ? value : undefined
}

function safeValidationErrors(body: ErrorBody | undefined): SafeValidationError[] {
  if (!Array.isArray(body?.errors)) return []
  return body.errors.flatMap((value) => {
    if (!value || typeof value !== 'object') return []
    const item = value as Record<string, unknown>
    const code = safeToken(item.code)
    const field = safeField(item.field)
    return code || field ? [{ code, field }] : []
  })
}

export function throwBackendError(response?: Response, body?: unknown, cause?: unknown): never {
  if (cause instanceof DOMException && cause.name === 'AbortError') throw cause
  const typedBody = body && typeof body === 'object' ? body as ErrorBody : undefined
  const timeout = cause instanceof DOMException && cause.name === 'TimeoutError'
  throw new BackendServiceError({
    status: response?.status,
    code: safeToken(typedBody?.code),
    correlationId: safeToken(
      response?.headers.get('X-Correlation-ID') ?? response?.headers.get('X-Request-ID'),
    ),
    validationErrors: safeValidationErrors(typedBody),
    network: !response && !timeout,
    timeout,
  })
}

type ApiClientOptions = {
  fetcher?: typeof fetch
  cookieSource?: () => string
  baseUrl?: string
  timeoutMs?: number
}

export function createApiClient(options: ApiClientOptions = {}) {
  const runtimeEnvironment = (import.meta as ImportMeta & {
    env?: { VITE_API_BASE_URL?: string }
  }).env
  const fetcher = options.fetcher ?? globalThis.fetch
  const timeoutMs = options.timeoutMs ?? 15_000
  const fetchWithDeadline: typeof fetch = async (input, init) => {
    const request = input instanceof Request ? input : new Request(input, init)
    const timeout = new AbortController()
    const timer = globalThis.setTimeout(() => {
      timeout.abort(new DOMException('Backend request timed out', 'TimeoutError'))
    }, timeoutMs)
    try {
      return await fetcher(new Request(request, {
        signal: AbortSignal.any([request.signal, timeout.signal]),
      }))
    } finally {
      globalThis.clearTimeout(timer)
    }
  }
  const client = createClient<paths>({
    baseUrl: options.baseUrl ?? runtimeEnvironment?.VITE_API_BASE_URL ?? '',
    credentials: 'include',
    fetch: fetchWithDeadline,
  })
  const cookieSource = options.cookieSource ?? (() => document.cookie)
  client.use({
    onRequest({ request, schemaPath }) {
      if (PUBLIC_UNSAFE_PATHS.has(schemaPath)) return
      for (const [name, value] of Object.entries(csrfHeader(request.method, cookieSource()))) {
        request.headers.set(name, value)
      }
    },
  })
  return client
}

export const apiClient = createApiClient()
