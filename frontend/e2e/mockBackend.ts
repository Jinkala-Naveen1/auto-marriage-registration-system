import type { Page } from '@playwright/test'

export async function installMockBackend(page: Page) {
  let authenticated = false
  let version = 0
  let draft: Record<string, unknown> = {}
  const evidence = new Map<string, Record<string, unknown>>()
  const application = (status = 'DRAFT') => ({
    id: 'draft-42', applicationNumber: 'TS-MRG-2026-000042', status, draft,
    version, updatedAt: '2026-08-22T10:00:00Z',
  })
  await page.route(/^https?:\/\/[^/]+\/api\//, async (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    if (path === '/api/auth/session') {
      return authenticated
        ? route.fulfill({ json: { role: 'CITIZEN', clientType: 'WEB' } })
        : route.fulfill({ status: 401, json: { code: 'AUTHENTICATION_REQUIRED', errors: [] } })
    }
    if (path === '/api/auth/otp-challenges') {
      return route.fulfill({ json: { challengeRef: '00000000-0000-0000-0000-000000000001', maskedDestination: '******3210' } })
    }
    if (path.endsWith('/verify')) {
      authenticated = true
      return route.fulfill({ json: { role: 'CITIZEN', clientType: 'WEB' } })
    }
    if (path === '/api/applications/mine') {
      return route.fulfill({ json: [{
        id: 'draft-2', applicationNumber: 'TS-MRG-2026-000002', status: 'CORRECTION_REQUESTED',
        brideName: 'Anjali', groomName: 'Ravi', updatedAt: '2026-08-09T09:30:00Z', nextAction: 'CONTINUE_EDITING',
        currentStep: 'MARRIAGE',
      }] })
    }
    if (path === '/api/applications' && request.method() === 'POST') {
      draft = request.postDataJSON()
      return route.fulfill({ status: 200, json: application() })
    }
    if (path === '/api/applications/draft-42' && request.method() === 'GET') {
      return route.fulfill({ json: application() })
    }
    if (path === '/api/applications/draft-42' && request.method() === 'PUT') {
      draft = request.postDataJSON(); version += 1
      return route.fulfill({ json: application() })
    }
    if (path === '/api/applications/draft-42/evidence' && request.method() === 'GET') {
      return route.fulfill({ json: [...evidence.values()] })
    }
    const evidenceMatch = path.match(/^\/api\/applications\/draft-42\/evidence\/([^/]+)$/)
    if (evidenceMatch && request.method() === 'PUT') {
      const body = request.postDataJSON() as { originalFilename: string; expectedVersion: number }
      const item = { type: evidenceMatch[1], originalFilename: body.originalFilename,
        reference: `evidence-${evidenceMatch[1]}`, status: 'PROVIDED', version: body.expectedVersion + 1,
        createdAt: '2026-08-22T10:00:00Z', updatedAt: '2026-08-22T10:00:00Z' }
      evidence.set(evidenceMatch[1], item)
      return route.fulfill({ json: item })
    }
    if (path === '/api/applications/draft-42/declarations' && request.method() === 'PUT') {
      return route.fulfill({ status: 204, body: '' })
    }
    if (path === '/api/applications/draft-42/submit' && request.method() === 'POST') {
      version += 1
      return route.fulfill({ json: application('SUBMITTED') })
    }
    if (path === '/api/auth/logout') {
      authenticated = false
      return route.fulfill({ status: 204, body: '' })
    }
    return route.fulfill({ status: 404, json: { code: 'NOT_FOUND', errors: [] } })
  })
}
