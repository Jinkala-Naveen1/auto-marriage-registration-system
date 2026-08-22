import { useCallback, useEffect, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import type { AuthenticationService } from '../../api/services'

export type SessionPhase = 'checking' | 'authenticated' | 'anonymous' | 'error'

export function useSessionController(authentication: AuthenticationService) {
  const [phase, setPhase] = useState<SessionPhase>('checking')
  const queryClient = useQueryClient()

  const authenticated = useCallback(() => setPhase('authenticated'), [])
  const unauthenticated = useCallback(() => {
    queryClient.removeQueries({ queryKey: ['citizen-dashboard'] })
    setPhase('anonymous')
  }, [queryClient])
  const restore = useCallback(async (signal?: AbortSignal) => {
    setPhase('checking')
    try {
      const session = await authentication.getSession(signal)
      setPhase(session.kind === 'citizen' ? 'authenticated' : 'anonymous')
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') return
      setPhase('error')
    }
  }, [authentication])

  useEffect(() => {
    const controller = new AbortController()
    void authentication.getSession(controller.signal)
      .then((session) => setPhase(session.kind === 'citizen' ? 'authenticated' : 'anonymous'))
      .catch((error: unknown) => {
        if (error instanceof DOMException && error.name === 'AbortError') return
        setPhase('error')
      })
    return () => controller.abort()
  }, [authentication])

  return { phase, authenticated, unauthenticated, restore }
}
