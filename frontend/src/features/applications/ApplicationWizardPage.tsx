import { useEffect, useRef } from 'react'
import { Alert } from '@mui/material'
import { useMutation, useQuery } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import type { ApplicationService, WizardStep } from '../../api/applicationModels'
import { emptyDraft, safeStep } from './draftProgress'
import { ApplicationWizardLayout } from './ApplicationWizardLayout'

export function ApplicationWizardPage({ applications, mode }: { applications: ApplicationService; mode: 'new' | 'edit' }) {
  const navigate = useNavigate()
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
  return <ApplicationWizardLayout step={step} loading={draft.isPending} error={draft.isError} onRetry={() => void draft.refetch()}>
    {draft.data && <Alert severity="info">Draft {draft.data.applicationNumber} loaded. Continue this step.</Alert>}
  </ApplicationWizardLayout>
}
