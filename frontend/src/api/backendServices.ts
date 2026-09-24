import type { createApiClient } from './http/apiClient'
import { apiClient, throwBackendError } from './http/apiClient'
import { mapApplicationSummary, mapSession } from './backendMappers'
import type { Services } from './services'
import type {
  CitizenApplication, CitizenApplicationStatus, DocumentExtraction, EvidenceItem, EvidenceType,
  SubmissionDocumentContent, SubmissionSnapshot,
} from './applicationModels'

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
    applications: {
      async createDraft(draft, signal) {
        const result = await execute(() => client.POST('/api/applications', { body: draft, signal }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapApplication(result.data)
      },
      async getDraft(id, signal) {
        const result = await execute(() => client.GET('/api/applications/{id}', {
          params: { path: { id } }, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapApplication(result.data)
      },
      async getStatus(id, signal) {
        const statusClient = client as unknown as {
          GET(path: string, options: { params: { path: { id: string } }; signal?: AbortSignal }): Promise<{
            data?: unknown; error?: unknown; response: Response
          }>
        }
        const result = await execute(() => statusClient.GET('/api/applications/{id}/status', {
          params: { path: { id } }, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapApplicationStatus(result.data)
      },
      async updateDraft(id, version, draft, signal) {
        const result = await execute(() => client.PUT('/api/applications/{id}', {
          params: { path: { id }, header: { 'If-Match': `"${version}"` } }, body: draft, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapApplication(result.data)
      },
      async listEvidence(id, signal) {
        const result = await execute(() => client.GET('/api/applications/{applicationId}/evidence', {
          params: { path: { applicationId: id } }, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return result.data.map(mapEvidence)
      },
      async uploadEvidence(id, type, file, expectedVersion, signal) {
        const documentClient = client as unknown as {
          PUT(path: string, options: Record<string, unknown>): Promise<{ data?: unknown; error?: unknown; response: Response }>
        }
        const body = new FormData()
        body.append('file', file)
        const result = await execute(() => documentClient.PUT('/api/applications/{applicationId}/documents/{type}', {
          params: { path: { applicationId: id, type }, query: { expectedVersion } }, body,
          bodySerializer: (value: unknown) => value, signal,
        }))
        if (result.error || !result.response.ok) throwBackendError(result.response, result.error)
      },
      async acceptDeclarations(id, signal) {
        const result = await execute(() => client.PUT('/api/applications/{applicationId}/declarations', {
          params: { path: { applicationId: id } },
          body: { acceptedDeclarations: ['INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT'] }, signal,
        }))
        if (result.error || !result.response.ok) throwBackendError(result.response, result.error)
      },
      async submit(id, version, idempotencyKey, signal) {
        const result = await execute(() => client.POST('/api/applications/{id}/submit', {
          params: { path: { id }, header: { 'If-Match': `"${version}"`, 'Idempotency-Key': idempotencyKey } }, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapApplication(result.data)
      },
      async getLatestSubmission(applicationId, signal) {
        const submissionClient = client as unknown as {
          GET(path: string, options: { params: { path: { applicationId: string } }; signal?: AbortSignal }): Promise<{
            data?: unknown; error?: unknown; response: Response
          }>
        }
        const result = await execute(() => submissionClient.GET('/api/applications/{applicationId}/submissions/latest', {
          params: { path: { applicationId } }, signal,
        }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapSubmissionSnapshot(result.data)
      },
      async getSubmission(applicationId, submissionNumber, signal) {
        const submissionClient = client as unknown as {
          GET(path: string, options: {
            params: { path: { applicationId: string; submissionNumber: number } }; signal?: AbortSignal
          }): Promise<{ data?: unknown; error?: unknown; response: Response }>
        }
        const result = await execute(() => submissionClient.GET(
          '/api/applications/{applicationId}/submissions/{submissionNumber}', {
            params: { path: { applicationId, submissionNumber } }, signal,
          }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapSubmissionSnapshot(result.data)
      },
      async getSubmissionDocument(applicationId, submissionNumber, type, disposition, signal) {
        return fetchSubmissionDocument(applicationId, submissionNumber, type, disposition, signal)
      },
      async getExtraction(applicationId, type, signal) {
        const extractionClient = client as unknown as {
          GET(path: string, options: {
            params: { path: { applicationId: string; type: string } }; signal?: AbortSignal
          }): Promise<{ data?: unknown; error?: unknown; response: Response }>
        }
        const result = await execute(() => extractionClient.GET(
          '/api/applications/{applicationId}/evidence/{type}/extraction', {
            params: { path: { applicationId, type } }, signal,
          }))
        if (result.error || !result.data) throwBackendError(result.response, result.error)
        return mapExtraction(result.data)
      },
    },
  }
}

async function fetchSubmissionDocument(
  applicationId: string,
  submissionNumber: number,
  type: EvidenceType,
  disposition: 'inline' | 'attachment',
  signal?: AbortSignal,
): Promise<SubmissionDocumentContent> {
  const runtimeEnvironment = (import.meta as ImportMeta & { env?: { VITE_API_BASE_URL?: string } }).env
  const baseUrl = runtimeEnvironment?.VITE_API_BASE_URL ?? ''
  const url = `${baseUrl}/api/applications/${encodeURIComponent(applicationId)}/submissions/`
    + `${submissionNumber}/documents/${type}?disposition=${disposition}`
  let response: Response
  try {
    response = await fetch(url, { credentials: 'include', signal })
  } catch (cause) {
    throwBackendError(undefined, undefined, cause)
  }
  if (!response.ok) {
    let body: unknown
    try {
      body = await response.clone().json()
    } catch {
      body = undefined
    }
    throwBackendError(response, body)
  }
  const disposedFilename = filenameFromContentDisposition(response.headers.get('Content-Disposition'))
  const blob = await response.blob()
  return {
    blob,
    filename: disposedFilename ?? 'document',
    mediaType: response.headers.get('Content-Type') ?? blob.type,
  }
}

function filenameFromContentDisposition(header: string | null): string | undefined {
  if (!header) return undefined
  const match = /filename="?([^";]+)"?/.exec(header)
  return match?.[1]
}

function mapExtraction(value: unknown): DocumentExtraction {
  if (!value || typeof value !== 'object') throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  const record = value as Record<string, unknown>
  if (typeof record.processingStatus !== 'string') {
    throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  }
  return record as unknown as DocumentExtraction
}

function mapSubmissionSnapshot(value: unknown): SubmissionSnapshot {
  if (!value || typeof value !== 'object') throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  const record = value as Record<string, unknown>
  if (typeof record.applicationId !== 'string' || typeof record.applicationNumber !== 'string'
      || typeof record.status !== 'string' || typeof record.submissionNumber !== 'number'
      || typeof record.submittedAt !== 'string' || !record.draft || typeof record.draft !== 'object'
      || !Array.isArray(record.acceptedDeclarations) || !Array.isArray(record.documents)
      || !Array.isArray(record.availableVersions)) {
    throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  }
  return record as unknown as SubmissionSnapshot
}

function mapApplicationStatus(value: unknown): CitizenApplicationStatus {
  if (!value || typeof value !== 'object') throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  const record = value as Record<string, unknown>
  if (typeof record.applicationNumber !== 'string' || typeof record.status !== 'string'
      || typeof record.nextAction !== 'string' || !Array.isArray(record.timeline)
      || record.timeline.some((item) => !item || typeof item !== 'object'
        || typeof (item as Record<string, unknown>).eventType !== 'string'
        || typeof (item as Record<string, unknown>).occurredAt !== 'string'
        || typeof (item as Record<string, unknown>).actorCategory !== 'string')) {
    throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  }
  return record as CitizenApplicationStatus
}

function mapApplication(value: Record<string, unknown>): CitizenApplication {
  if (typeof value.id !== 'string' || typeof value.applicationNumber !== 'string'
      || typeof value.status !== 'string' || typeof value.version !== 'number'
      || typeof value.updatedAt !== 'string' || !value.draft || typeof value.draft !== 'object') {
    throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  }
  return {
    id: value.id, applicationNumber: value.applicationNumber, status: value.status,
    draft: value.draft as CitizenApplication['draft'], version: value.version, updatedAt: value.updatedAt,
  }
}

function mapEvidence(value: Record<string, unknown>): EvidenceItem {
  if (typeof value.type !== 'string' || typeof value.originalFilename !== 'string'
      || typeof value.reference !== 'string' || typeof value.status !== 'string'
      || typeof value.version !== 'number' || typeof value.createdAt !== 'string'
      || typeof value.updatedAt !== 'string') {
    throwBackendError(new Response(null, { status: 502 }), { code: 'INVALID_BACKEND_RESPONSE' })
  }
  return value as EvidenceItem
}
