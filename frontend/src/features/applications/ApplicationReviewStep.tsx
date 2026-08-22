import { Alert, Button, Checkbox, FormControlLabel, Paper, Stack, Typography } from '@mui/material'
import { useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { EVIDENCE_TYPES, type ApplicationService, type CitizenApplication } from '../../api/applicationModels'
import type { WizardStep } from '../../api/applicationModels'
import { BackendServiceError } from '../../api/http/apiClient'
import { finalDraftSchema } from './applicationSchemas'
import { EvidenceChecklist } from './EvidenceChecklist'
import { useTranslation } from 'react-i18next'

export function ApplicationReviewStep({ application, applications, onPrevious, onSubmitted, onUnauthenticated = () => undefined, onReload = () => undefined, onGoToStep = () => undefined }: {
  application: CitizenApplication
  applications: ApplicationService
  onPrevious: () => void
  onSubmitted: (application: CitizenApplication) => void
  onUnauthenticated?: () => void
  onReload?: () => void
  onGoToStep?: (step: WizardStep) => void
}) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const evidence = useQuery({ queryKey: ['application-evidence', application.id], queryFn: async ({ signal }) => {
    try { return await applications.listEvidence(application.id, signal) }
    catch (error) {
      if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
      throw error
    }
  } })
  const [accurate, setAccurate] = useState(false)
  const [consent, setConsent] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [failure, setFailure] = useState<string>()
  const [violations, setViolations] = useState<string[]>([])
  const violationsRef = useRef<HTMLDivElement>(null)
  const submitKey = useRef(`wizard-${crypto.randomUUID()}`)
  const draftReady = finalDraftSchema.safeParse(application.draft).success
  const evidenceReady = EVIDENCE_TYPES.every((type) => evidence.data?.some((item) => item.type === type))
  useEffect(() => { if (violations.length > 0) violationsRef.current?.focus() }, [violations])
  const violationLabel = (field: string, target: WizardStep) => {
    const witnessMatch = field.match(/^witnesses\[(\d+)]/)
    const party = target === 'bride' ? t('bride') : target === 'groom' ? t('groom')
      : witnessMatch ? t('witness', { number: Number(witnessMatch[1]) + 1 }) : undefined
    const leaf = field.split('.').at(-1)
    if (leaf === 'legalName' && party) return t('legalName', { party })
    if (leaf === 'dateOfBirth' && party) return t('dateOfBirth', { party })
    if (leaf === 'mobileNumber' && party) return t('mobileNumber', { party })
    if (field.endsWith('identity.type') && party) return t('identityType', { party })
    if (field.endsWith('identity.value') && party) return t('identityValue', { party })
    if (leaf === 'line1' && party) return t('addressLine1', { party })
    if (leaf === 'line2' && party) return t('addressLine2', { party })
    if ((leaf === 'city' || leaf === 'locality') && party) return t('city', { party })
    if (leaf === 'state' && party) return t('state', { party })
    if (leaf === 'postalCode' && party) return t('postalCode', { party })
    if (leaf === 'applicationType') return t('applicationTypeLabel')
    if (leaf === 'registrationOffice') return t('registrationOfficeLabel')
    if (leaf === 'marriageDate') return t('marriageDate')
    if (leaf === 'place') return t('marriagePlace')
    if (leaf === 'venue') return t('marriageVenue')
    if (leaf === 'category') return t('marriageCategory')
    if (leaf === 'jurisdiction') return target === 'marriage' ? t('marriageJurisdiction') : t('jurisdictionLabel')
    const section = target === 'bride' ? t('wizardBride') : target === 'groom' ? t('wizardGroom') : target === 'marriage' ? t('wizardMarriage') : target === 'witnesses' ? t('wizardWitnesses') : t('wizardApplication')
    return `${section}: ${field}`
  }
  const saveEvidence = async (type: (typeof EVIDENCE_TYPES)[number], filename: string, version: number) => {
    let saved
    try { saved = await applications.provideEvidence(application.id, type, filename, version) }
    catch (error) {
      if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
      if (error instanceof BackendServiceError && error.code === 'STALE_EVIDENCE_VERSION') await evidence.refetch()
      throw error
    }
    queryClient.setQueryData(['application-evidence', application.id], (current: typeof evidence.data) => [
      ...(current ?? []).filter((item) => item.type !== type), saved,
    ])
  }
  const submit = async () => {
    setFailure(undefined); setViolations([]); setSubmitting(true)
    try {
      await applications.acceptDeclarations(application.id)
      onSubmitted(await applications.submit(application.id, application.version, submitKey.current))
    } catch (error) {
      if (error instanceof BackendServiceError && error.status === 401) onUnauthenticated()
      else if (error instanceof BackendServiceError && error.code === 'STALE_APPLICATION_VERSION') {
        onReload(); setFailure(t('staleApplication'))
      } else if (error instanceof BackendServiceError && error.code === 'SUBMISSION_NOT_READY') {
        setViolations(error.validationErrors.map((item) => item.field).filter((field): field is string => Boolean(field)))
        setFailure(t('notReady'))
      } else setFailure(t('submitError'))
    }
    finally { setSubmitting(false) }
  }
  return <Stack spacing={3}>
    <Paper variant="outlined" sx={{ p: 3 }}><Stack spacing={1}>
      <Typography variant="h6">{t('applicationSummary')}</Typography>
      <Typography><strong>{t('applicationLabel')}:</strong> {application.applicationNumber}</Typography>
      <Typography><strong>{t('brideSummary')}:</strong> {application.draft.bride?.legalName}</Typography>
      <Typography><strong>{t('groomSummary')}:</strong> {application.draft.groom?.legalName}</Typography>
      <Typography><strong>{t('marriageDate')}:</strong> {application.draft.marriage?.marriageDate}</Typography>
    </Stack></Paper>
    {!draftReady && <Alert severity="error">{t('incompleteDraft')}</Alert>}
    {evidence.isPending && <Typography role="status">{t('loadingEvidence')}</Typography>}
    {evidence.isError && <Alert severity="error" action={<Button onClick={() => void evidence.refetch()}>{t('tryAgain')}</Button>}>{t('loadEvidenceError')}</Alert>}
    {evidence.data && <EvidenceChecklist items={evidence.data} onSave={saveEvidence} />}
    <Paper variant="outlined" sx={{ p: 3 }}><Stack>
      <Typography variant="h6">{t('requiredDeclarations')}</Typography>
      <FormControlLabel control={<Checkbox checked={accurate} onChange={(_, value) => setAccurate(value)} />} label={t('accurateDeclaration')} />
      <FormControlLabel control={<Checkbox checked={consent} onChange={(_, value) => setConsent(value)} />} label={t('consentDeclaration')} />
    </Stack></Paper>
    {failure && <Alert severity="error">{failure}</Alert>}
    {violations.length > 0 && <Alert severity="error" tabIndex={-1} ref={violationsRef}>
      <Typography component="h2" variant="h6">{t('itemsToCorrect')}</Typography>
      <Stack component="ul" sx={{ m: 0 }}>
        {violations.map((field) => {
          const target: WizardStep = field.startsWith('bride') ? 'bride' : field.startsWith('groom') ? 'groom' : field.startsWith('marriage') ? 'marriage' : field.startsWith('witness') ? 'witnesses' : 'application'
          return <li key={field}><Button onClick={() => onGoToStep(target)}>{violationLabel(field, target)}</Button></li>
        })}
      </Stack>
    </Alert>}
    <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
      <Button variant="outlined" disabled={submitting} onClick={onPrevious}>{t('previous')}</Button>
      <Button variant="contained" disabled={submitting || !draftReady || !evidenceReady || !accurate || !consent} onClick={() => void submit()}>
        {submitting ? t('submitting') : t('submitApplication')}
      </Button>
    </Stack>
  </Stack>
}
