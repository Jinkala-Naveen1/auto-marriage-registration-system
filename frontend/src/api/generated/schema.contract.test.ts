import { describe, expectTypeOf, it } from 'vitest'
import type { components, paths } from './schema'

type CanonicalPath =
  | '/api/auth/otp-challenges'
  | '/api/auth/otp-challenges/{challengeRef}/verify'
  | '/api/auth/session'
  | '/api/auth/logout'
  | '/api/applications/mine'
  | '/api/applications'
  | '/api/applications/{id}'
  | '/api/applications/{id}/submit'
  | '/api/applications/{applicationId}/evidence'
  | '/api/applications/{applicationId}/evidence/{type}'
  | '/api/applications/{applicationId}/declarations'

type CanonicalPathsPresent = Exclude<CanonicalPath, keyof paths> extends never ? true : false
type ChallengeRequest = components['schemas']['ChallengeRequest']
type SessionResponse = components['schemas']['SessionResponse']
type ApplicationSummary = components['schemas']['ApplicationSummary']
type ApiError = components['schemas']['ApiError']

describe('generated OpenAPI contract', () => {
  it('exposes the canonical DEV-006 paths without relying on deprecated aliases', () => {
    expectTypeOf<CanonicalPathsPresent>().toEqualTypeOf<true>()
    expectTypeOf<paths['/api/auth/otp-challenges']['post']>().not.toBeNever()
    expectTypeOf<paths['/api/auth/otp-challenges/{challengeRef}/verify']['post']>().not.toBeNever()
    expectTypeOf<paths['/api/auth/session']['get']>().not.toBeNever()
    expectTypeOf<paths['/api/auth/logout']['post']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/mine']['get']>().not.toBeNever()
  })

  it('preserves the generated frontend transport schemas', () => {
    expectTypeOf<ChallengeRequest>().toMatchTypeOf<{ clientType?: 'WEB' | 'MOBILE' }>()
    expectTypeOf<SessionResponse>().toMatchTypeOf<{
      userId?: string
      mobileNumber?: string
      role?: string
      clientType?: 'WEB' | 'MOBILE'
      token?: string
    }>()
    expectTypeOf<ApplicationSummary>().toMatchTypeOf<{
      id?: string
      applicationNumber?: string
      status?: string
      brideName?: string
      groomName?: string
      updatedAt?: string
      nextAction?: string
    }>()
    expectTypeOf<ApiError>().toMatchTypeOf<{
      code?: string
      message?: string
      errors?: Array<{ code?: string; field?: string; message?: string }>
    }>()
  })

  it('exposes the complete citizen application workflow contract', () => {
    expectTypeOf<CanonicalPathsPresent>().toEqualTypeOf<true>()
    expectTypeOf<paths['/api/applications']['post']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{id}']['get']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{id}']['put']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{id}/submit']['post']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{applicationId}/evidence']['get']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{applicationId}/evidence/{type}']['put']>().not.toBeNever()
    expectTypeOf<paths['/api/applications/{applicationId}/declarations']['put']>().not.toBeNever()
  })
})
