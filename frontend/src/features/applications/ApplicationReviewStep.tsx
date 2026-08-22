import { Alert, Button, Checkbox, FormControlLabel, Paper, Stack, Typography } from '@mui/material'
import { useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { EVIDENCE_TYPES, type ApplicationService, type CitizenApplication } from '../../api/applicationModels'
import { finalDraftSchema } from './applicationSchemas'
import { EvidenceChecklist } from './EvidenceChecklist'

export function ApplicationReviewStep({ application, applications, onPrevious, onSubmitted }: {
  application: CitizenApplication
  applications: ApplicationService
  onPrevious: () => void
  onSubmitted: (application: CitizenApplication) => void
}) {
  const queryClient = useQueryClient()
  const evidence = useQuery({ queryKey: ['application-evidence', application.id], queryFn: ({ signal }) => applications.listEvidence(application.id, signal) })
  const [accurate, setAccurate] = useState(false)
  const [consent, setConsent] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [failure, setFailure] = useState<string>()
  const submitKey = useRef(`wizard-${crypto.randomUUID()}`)
  const draftReady = finalDraftSchema.safeParse(application.draft).success
  const evidenceReady = EVIDENCE_TYPES.every((type) => evidence.data?.some((item) => item.type === type))
  const saveEvidence = async (type: (typeof EVIDENCE_TYPES)[number], filename: string, version: number) => {
    const saved = await applications.provideEvidence(application.id, type, filename, version)
    queryClient.setQueryData(['application-evidence', application.id], (current: typeof evidence.data) => [
      ...(current ?? []).filter((item) => item.type !== type), saved,
    ])
  }
  const submit = async () => {
    setFailure(undefined); setSubmitting(true)
    try {
      await applications.acceptDeclarations(application.id)
      onSubmitted(await applications.submit(application.id, application.version, submitKey.current))
    } catch { setFailure('The application could not be submitted. Review the details and try again.') }
    finally { setSubmitting(false) }
  }
  return <Stack spacing={3}>
    <Paper variant="outlined" sx={{ p: 3 }}><Stack spacing={1}>
      <Typography variant="h6">Application summary</Typography>
      <Typography><strong>Application:</strong> {application.applicationNumber}</Typography>
      <Typography><strong>Bride:</strong> {application.draft.bride?.legalName}</Typography>
      <Typography><strong>Groom:</strong> {application.draft.groom?.legalName}</Typography>
      <Typography><strong>Marriage date:</strong> {application.draft.marriage?.marriageDate}</Typography>
    </Stack></Paper>
    {!draftReady && <Alert severity="error">Some application details are incomplete. Return to the earlier steps and correct them.</Alert>}
    {evidence.isPending && <Typography role="status">Loading evidence…</Typography>}
    {evidence.isError && <Alert severity="error" action={<Button onClick={() => void evidence.refetch()}>Try again</Button>}>Unable to load evidence.</Alert>}
    {evidence.data && <EvidenceChecklist items={evidence.data} onSave={saveEvidence} />}
    <Paper variant="outlined" sx={{ p: 3 }}><Stack>
      <Typography variant="h6">Required declarations</Typography>
      <FormControlLabel control={<Checkbox checked={accurate} onChange={(_, value) => setAccurate(value)} />} label="I confirm the information is accurate" />
      <FormControlLabel control={<Checkbox checked={consent} onChange={(_, value) => setConsent(value)} />} label="I confirm both parties consent" />
    </Stack></Paper>
    {failure && <Alert severity="error">{failure}</Alert>}
    <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
      <Button variant="outlined" disabled={submitting} onClick={onPrevious}>Previous</Button>
      <Button variant="contained" disabled={submitting || !draftReady || !evidenceReady || !accurate || !consent} onClick={() => void submit()}>
        {submitting ? 'Submitting…' : 'Submit application'}
      </Button>
    </Stack>
  </Stack>
}
