import { useCallback, useEffect, useRef, useState } from 'react'
import { Alert } from '@mui/material'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import type { ApplicationService, CitizenApplication, WizardStep } from '../../api/applicationModels'
import { BackendServiceError } from '../../api/http/apiClient'
import { useTranslation } from 'react-i18next'
import { emptyDraft, mergeStep, nextStep, previousStep, safeStep } from './draftProgress'
import { ApplicationWizardLayout } from './ApplicationWizardLayout'
import { ApplicationDetailsStep } from './ApplicationDetailsStep'
import { PartyDetailsStep } from './PartyDetailsStep'
import { MarriageDetailsStep } from './MarriageDetailsStep'
import { WitnessesStep } from './WitnessesStep'
import { ApplicationReviewStep } from './ApplicationReviewStep'

export function ApplicationWizardPage({ applications, mode, onUnauthenticated = () => undefined }: { applications: ApplicationService; mode: 'new' | 'edit'; onUnauthenticated?: () => void }) {
  const navigate = useNavigate()
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const params = useParams<{ applicationId: string; step: string }>()
  const creationPromise = useRef<Promise<CitizenApplication> | undefined>(undefined)
  const [creation, setCreation] = useState<'pending' | 'error'>('pending')
  const [createAttempt, setCreateAttempt] = useState(0)
  const [conflict, setConflict] = useState(false)
  const draft = useQuery({
    queryKey: ['citizen-application', params.applicationId],
    queryFn: async ({ signal }) => {
      try { return await applications.getDraft(params.applicationId!, signal) }
      catch (error) {
        if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
        throw error
      }
    },
    enabled: mode === 'edit' && Boolean(params.applicationId), retry: 1,
  })
  const enterCreatedDraft = useCallback((application: Awaited<ReturnType<ApplicationService['createDraft']>>) => {
    queryClient.setQueryData(['citizen-application', application.id], application)
    navigate(`/citizen/applications/${application.id}/edit/application`, { replace: true })
  }, [navigate, queryClient])

  useEffect(() => {
    if (mode !== 'new') return
    creationPromise.current ??= applications.createDraft(emptyDraft())
    let active = true
    creationPromise.current
      .then(enterCreatedDraft)
      .catch((error: unknown) => {
        if (!active) return
        if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
        else setCreation('error')
      })
    return () => { active = false }
  }, [applications, createAttempt, enterCreatedDraft, mode, onUnauthenticated])

  useEffect(() => {
    if (!draft.data || mode !== 'edit') return
    const resolved = safeStep(params.step, draft.data.draft)
    if (resolved !== params.step) navigate(`/citizen/applications/${draft.data.id}/edit/${resolved}`, { replace: true })
  }, [draft.data, mode, navigate, params.step])

  if (mode === 'new') return <ApplicationWizardLayout step="application" loading={creation === 'pending'}
    error={creation === 'error'} onRetry={() => { creationPromise.current = undefined; setCreation('pending'); setCreateAttempt((value) => value + 1) }} />

  const step: WizardStep = draft.data ? safeStep(params.step, draft.data.draft) : 'application'
  const save = async (values: unknown) => {
    if (!draft.data || step === 'review') return
    const merged = mergeStep(draft.data.draft, step, values)
    let updated: CitizenApplication
    try {
      updated = await applications.updateDraft(draft.data.id, draft.data.version, merged)
    } catch (error) {
      if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
      if (error instanceof BackendServiceError && error.code === 'STALE_APPLICATION_VERSION') {
        await draft.refetch(); setConflict(true)
      }
      throw error
    }
    queryClient.setQueryData(['citizen-application', updated.id], updated)
    navigate(`/citizen/applications/${updated.id}/edit/${nextStep(step)}`)
  }
  const previous = () => draft.data && navigate(`/citizen/applications/${draft.data.id}/edit/${previousStep(step)}`)
  return <ApplicationWizardLayout step={step} loading={draft.isPending} error={draft.isError} onRetry={() => void draft.refetch()}>
    {conflict && <Alert severity="warning">{t('staleApplication')}</Alert>}
    {draft.data && step === 'application' && <ApplicationDetailsStep value={draft.data.draft.application ?? {}} onSave={save} />}
    {draft.data && step === 'bride' && <PartyDetailsStep party="bride" value={draft.data.draft.bride ?? { legalName: '' }} onSave={save} onPrevious={previous} applications={applications} applicationId={draft.data.id} />}
    {draft.data && step === 'groom' && <PartyDetailsStep party="groom" value={draft.data.draft.groom ?? { legalName: '' }} onSave={save} onPrevious={previous} applications={applications} applicationId={draft.data.id} />}
    {draft.data && step === 'marriage' && <MarriageDetailsStep value={draft.data.draft.marriage ?? {}} onSave={save} onPrevious={previous} applications={applications} applicationId={draft.data.id} />}
    {draft.data && step === 'witnesses' && <WitnessesStep value={draft.data.draft.witnesses ?? []} onSave={save} onPrevious={previous} />}
    {draft.data && step === 'review' && <ApplicationReviewStep application={draft.data} applications={applications} onPrevious={previous} onUnauthenticated={onUnauthenticated} onReload={() => void draft.refetch()} onGoToStep={(target) => navigate(`/citizen/applications/${draft.data.id}/edit/${target}`)}
      onSubmitted={(submitted) => navigate(`/citizen/applications/${submitted.id}/status`, { replace: true, state: { submitted: true } })} />}
  </ApplicationWizardLayout>
}
