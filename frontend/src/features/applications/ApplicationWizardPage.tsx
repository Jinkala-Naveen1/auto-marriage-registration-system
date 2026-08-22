import { useEffect, useRef } from 'react'
import { Alert } from '@mui/material'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import type { ApplicationService, WizardStep } from '../../api/applicationModels'
import { emptyDraft, mergeStep, nextStep, previousStep, safeStep } from './draftProgress'
import { ApplicationWizardLayout } from './ApplicationWizardLayout'
import { ApplicationDetailsStep } from './ApplicationDetailsStep'
import { PartyDetailsStep } from './PartyDetailsStep'
import { MarriageDetailsStep } from './MarriageDetailsStep'
import { WitnessesStep } from './WitnessesStep'
import { ApplicationReviewStep } from './ApplicationReviewStep'

export function ApplicationWizardPage({ applications, mode }: { applications: ApplicationService; mode: 'new' | 'edit' }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const params = useParams<{ applicationId: string; step: string }>()
  const creating = useRef(false)
  const create = useMutation({ mutationFn: () => applications.createDraft(emptyDraft()) })
  const draft = useQuery({
    queryKey: ['citizen-application', params.applicationId],
    queryFn: ({ signal }) => applications.getDraft(params.applicationId!, signal),
    enabled: mode === 'edit' && Boolean(params.applicationId), retry: 1,
  })

  useEffect(() => {
    if (mode !== 'new' || creating.current) return
    creating.current = true
    create.mutate(undefined, {
      onSuccess: (application) => navigate(`/citizen/applications/${application.id}/edit/application`, { replace: true }),
    })
  }, [create, mode, navigate])

  useEffect(() => {
    if (!draft.data || mode !== 'edit') return
    const resolved = safeStep(params.step, draft.data.draft)
    if (resolved !== params.step) navigate(`/citizen/applications/${draft.data.id}/edit/${resolved}`, { replace: true })
  }, [draft.data, mode, navigate, params.step])

  if (mode === 'new') return <ApplicationWizardLayout step="application" loading={create.isPending}
    error={create.isError} onRetry={() => { creating.current = true; create.mutate(undefined, { onSuccess: (application) => navigate(`/citizen/applications/${application.id}/edit/application`, { replace: true }) }) }} />

  const step: WizardStep = draft.data ? safeStep(params.step, draft.data.draft) : 'application'
  const save = async (values: unknown) => {
    if (!draft.data || step === 'review') return
    const merged = mergeStep(draft.data.draft, step, values)
    const updated = await applications.updateDraft(draft.data.id, draft.data.version, merged)
    queryClient.setQueryData(['citizen-application', updated.id], updated)
    navigate(`/citizen/applications/${updated.id}/edit/${nextStep(step)}`)
  }
  const previous = () => draft.data && navigate(`/citizen/applications/${draft.data.id}/edit/${previousStep(step)}`)
  return <ApplicationWizardLayout step={step} loading={draft.isPending} error={draft.isError} onRetry={() => void draft.refetch()}>
    {draft.data && step === 'application' && <ApplicationDetailsStep value={draft.data.draft.application ?? {}} onSave={save} />}
    {draft.data && step === 'bride' && <PartyDetailsStep party="bride" value={draft.data.draft.bride ?? { legalName: '' }} onSave={save} onPrevious={previous} />}
    {draft.data && step === 'groom' && <PartyDetailsStep party="groom" value={draft.data.draft.groom ?? { legalName: '' }} onSave={save} onPrevious={previous} />}
    {draft.data && step === 'marriage' && <MarriageDetailsStep value={draft.data.draft.marriage ?? {}} onSave={save} onPrevious={previous} />}
    {draft.data && step === 'witnesses' && <WitnessesStep value={draft.data.draft.witnesses ?? []} onSave={save} onPrevious={previous} />}
    {draft.data && step === 'review' && <ApplicationReviewStep application={draft.data} applications={applications} onPrevious={previous}
      onSubmitted={() => navigate('/citizen/dashboard', { replace: true, state: { submitted: true } })} />}
  </ApplicationWizardLayout>
}
