import { useEffect, useRef } from 'react'
import { Alert, Button, CircularProgress, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { ApplicationService } from '../../api/applicationModels'
import { BackendServiceError } from '../../api/http/apiClient'
import { normalizeServiceError } from '../../api/normalizeServiceError'
import {
  SubmissionDeclarationsSection, SubmissionMarriageSection, SubmissionPartySection,
  SubmissionSummarySection, SubmissionVersionSelector, SubmissionWitnessesSection,
} from './SubmissionDetailsSections'
import { SubmissionDocumentGallery } from './SubmissionDocumentGallery'

export function SubmittedApplicationDetailsPage({ applications, applicationId, onUnauthenticated = () => undefined }: {
  applications: ApplicationService
  applicationId: string
  onUnauthenticated?: () => void
}) {
  const { t } = useTranslation()
  const [searchParams, setSearchParams] = useSearchParams()
  const requestedVersion = searchParams.get('submission')
  const submissionNumber = requestedVersion ? Number(requestedVersion) : undefined
  const errorRef = useRef<HTMLDivElement>(null)

  const submission = useQuery({
    queryKey: ['citizen-submission', applicationId, submissionNumber ?? 'latest'],
    queryFn: ({ signal }) => submissionNumber
      ? applications.getSubmission(applicationId, submissionNumber, signal)
      : applications.getLatestSubmission(applicationId, signal),
    retry: false,
  })

  const failure = submission.error instanceof BackendServiceError ? submission.error : undefined
  const normalized = submission.error
    ? normalizeServiceError(submission.error as Parameters<typeof normalizeServiceError>[0])
    : undefined

  useEffect(() => {
    if (normalized?.kind === 'unauthenticated') onUnauthenticated()
  }, [normalized?.kind, onUnauthenticated])

  useEffect(() => {
    if (submission.isError) errorRef.current?.focus()
  }, [submission.isError, submissionNumber])

  const selectVersion = (number: number) => {
    setSearchParams((params) => {
      const next = new URLSearchParams(params)
      next.set('submission', String(number))
      return next
    })
  }

  const errorMessage = failure?.status === 404
    ? t('submissionNotFound')
    : failure?.code === 'APPLICATION_NOT_SUBMITTED'
      ? t('submissionNotSubmittedYet')
      : normalized?.kind === 'network' || normalized?.kind === 'timeout'
        ? t('networkError')
        : t('loadSubmissionError')

  return <Stack spacing={3}>
    {submission.isPending
      && <Stack direction="row" role="status" sx={{ gap: 2 }}><CircularProgress size={24} />{t('loadingSubmission')}</Stack>}
    {submission.isError && normalized?.kind !== 'unauthenticated'
      && <Alert ref={errorRef} tabIndex={-1} severity="error"
        action={<Button onClick={() => void submission.refetch()}>{t('tryAgain')}</Button>}>
        <Stack spacing={1}>
          <span>{errorMessage}</span>
          {failure?.code === 'APPLICATION_NOT_SUBMITTED'
            && <Button component={Link} to={`/citizen/applications/${applicationId}/edit/application`}
              sx={{ alignSelf: 'flex-start' }}>{t('backToDraft')}</Button>}
        </Stack>
      </Alert>}
    {submission.data && <>
      <Typography component="h1" variant="h2">
        {t('submittedApplicationDetailsTitle', { number: submission.data.applicationNumber })}
      </Typography>
      <SubmissionVersionSelector versions={submission.data.availableVersions}
        selected={submission.data.submissionNumber} onChange={selectVersion} />
      <SubmissionSummarySection application={submission.data.draft.application} />
      <SubmissionPartySection party="bride" value={submission.data.draft.bride} />
      <SubmissionPartySection party="groom" value={submission.data.draft.groom} />
      <SubmissionMarriageSection marriage={submission.data.draft.marriage} />
      <SubmissionWitnessesSection witnesses={submission.data.draft.witnesses} />
      <SubmissionDeclarationsSection accepted={submission.data.acceptedDeclarations} />
      <SubmissionDocumentGallery applications={applications} applicationId={applicationId}
        submissionNumber={submission.data.submissionNumber} documents={submission.data.documents} />
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
        <Button component={Link} to={`/citizen/applications/${applicationId}/status`}>{t('trackApplication')}</Button>
        <Button component={Link} to="/citizen/dashboard">{t('backDashboard')}</Button>
      </Stack>
    </>}
  </Stack>
}
