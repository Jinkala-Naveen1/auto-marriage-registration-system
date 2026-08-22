import { describe, expect, test, vi } from 'vitest'
import { createBackendServices } from './backendServices'
import { createApiClient } from './http/apiClient'
import { emptyDraftFixture } from './applicationModels'

const APP_ID = '00000000-0000-0000-0000-000000000042'

function applicationResponse(version = 1, status = 'DRAFT') {
  return {
    id: APP_ID, applicationNumber: 'MAR-42', ownerId: '00000000-0000-0000-0000-000000000001',
    status, draft: emptyDraftFixture(), version,
    createdAt: '2026-08-22T10:00:00Z', updatedAt: '2026-08-22T10:00:00Z', history: [],
  }
}

describe('citizen application backend service', () => {
  test('uses authoritative draft paths and concurrency headers', async () => {
    const requests: Request[] = []
    const fetcher = vi.fn<typeof fetch>(async (input) => {
      const request = input as Request
      requests.push(request)
      return Response.json(applicationResponse(request.method === 'PUT' ? 4 : 1))
    })
    const services = createBackendServices(createApiClient({ fetcher, baseUrl: 'http://localhost', cookieSource: () => '' }))
    const draft = emptyDraftFixture()

    await services.applications!.createDraft(draft)
    await services.applications!.getDraft(APP_ID)
    const updated = await services.applications!.updateDraft(APP_ID, 3, draft)

    expect(requests.map((request) => [request.method, new URL(request.url).pathname])).toEqual([
      ['POST', '/api/applications'], ['GET', `/api/applications/${APP_ID}`], ['PUT', `/api/applications/${APP_ID}`],
    ])
    expect(requests[2].headers.get('If-Match')).toBe('"3"')
    expect(await requests[2].json()).toEqual(draft)
    expect(updated.version).toBe(4)
  })

  test('sends only filename metadata and backend evidence version', async () => {
    let captured: Request | undefined
    const fetcher = vi.fn<typeof fetch>(async (input) => {
      captured = input as Request
      return Response.json({
        type: 'BRIDE_IDENTITY', originalFilename: 'bride-id.pdf', reference: 'opaque-reference',
        status: 'PROVIDED', version: 2, createdAt: '2026-08-22T10:00:00Z', updatedAt: '2026-08-22T10:01:00Z',
      })
    })
    const services = createBackendServices(createApiClient({ fetcher, baseUrl: 'http://localhost', cookieSource: () => '' }))

    const evidence = await services.applications!.provideEvidence(APP_ID, 'BRIDE_IDENTITY', 'bride-id.pdf', 1)

    expect(new URL(captured!.url).pathname).toBe(`/api/applications/${APP_ID}/evidence/BRIDE_IDENTITY`)
    expect(await captured!.json()).toEqual({ originalFilename: 'bride-id.pdf', expectedVersion: 1 })
    expect(evidence).toMatchObject({ type: 'BRIDE_IDENTITY', version: 2, reference: 'opaque-reference' })
  })

  test('accepts both declarations and retains caller idempotency data for submit', async () => {
    const requests: Request[] = []
    const fetcher = vi.fn<typeof fetch>(async (input) => {
      const request = input as Request
      requests.push(request)
      if (new URL(request.url).pathname.endsWith('/declarations')) return Response.json([])
      return Response.json(applicationResponse(8, 'SUBMITTED'))
    })
    const services = createBackendServices(createApiClient({ fetcher, baseUrl: 'http://localhost', cookieSource: () => '' }))

    await services.applications!.acceptDeclarations(APP_ID)
    const submitted = await services.applications!.submit(APP_ID, 7, 'wizard-submit-123')

    expect(await requests[0].json()).toEqual({
      acceptedDeclarations: ['INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT'],
    })
    expect(requests[1].headers.get('If-Match')).toBe('"7"')
    expect(requests[1].headers.get('Idempotency-Key')).toBe('wizard-submit-123')
    expect(submitted.status).toBe('SUBMITTED')
  })
})
