import type { Page } from '@playwright/test'

export async function installMockBackend(page: Page) {
  let authenticated = false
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
      }] })
    }
    if (path === '/api/auth/logout') {
      authenticated = false
      return route.fulfill({ status: 204, body: '' })
    }
    return route.fulfill({ status: 404, json: { code: 'NOT_FOUND', errors: [] } })
  })
}
