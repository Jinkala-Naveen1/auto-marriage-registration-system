import { useState } from 'react'
import { Alert, Button, CircularProgress, Paper, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import type { ApplicationService, EvidenceType, ExtractedFields } from '../../api/applicationModels'
import { ACCEPTED_TYPES, MAXIMUM_BYTES } from './evidenceUploadPolicy'

const PENDING_STATUSES = new Set(['OCR_PENDING', 'OCR_PROCESSING'])

function Field({ label, value }: { label: string; value: string }) {
  return <div><Typography component="dt" variant="body2" color="text.secondary">{label}</Typography>
    <Typography component="dd" sx={{ m: 0, mb: 0.5 }}>{value}</Typography></div>
}

export function DocumentExtractionUploader({ applications, applicationId, evidenceType, label, fields, onApply }: {
  applications: ApplicationService
  applicationId: string
  evidenceType: EvidenceType
  label: string
  fields: { key: keyof ExtractedFields; label: string }[]
  onApply: (fields: ExtractedFields) => void
}) {
  const { t } = useTranslation()
  const [error, setError] = useState<string>()
  const [uploading, setUploading] = useState(false)
  const [uploaded, setUploaded] = useState(false)
  const [applied, setApplied] = useState(false)

  const evidence = useQuery({
    queryKey: ['application-evidence', applicationId],
    queryFn: ({ signal }) => applications.listEvidence(applicationId, signal),
  })
  const extraction = useQuery({
    queryKey: ['document-extraction', applicationId, evidenceType],
    queryFn: ({ signal }) => applications.getExtraction(applicationId, evidenceType, signal),
    enabled: uploaded,
    refetchInterval: (query) => {
      const status = query.state.data?.processingStatus
      return status && PENDING_STATUSES.has(status) ? 1500 : false
    },
    // OCR keeps running server-side regardless of tab focus (e.g. a citizen switching apps
    // mid-upload on mobile), so keep polling while backgrounded rather than pausing until refocus.
    refetchIntervalInBackground: true,
  })

  const choose = async (file?: File) => {
    if (!file) return
    setError(undefined)
    if (!ACCEPTED_TYPES.includes(file.type)) { setError(t('documentTypeInvalid')); return }
    if (file.size > MAXIMUM_BYTES) { setError(t('documentTooLarge')); return }
    const expectedVersion = evidence.data?.find((item) => item.type === evidenceType)?.version ?? 0
    setUploading(true)
    try {
      await applications.uploadEvidence(applicationId, evidenceType, file, expectedVersion)
      setUploaded(true)
      setApplied(false)
      await evidence.refetch()
    } catch {
      setError(t('documentUploadError'))
    } finally {
      setUploading(false)
    }
  }

  const processing = extraction.data?.processingStatus
  const complete = processing === 'OCR_COMPLETE' && extraction.data?.fields
  const failed = processing === 'OCR_FAILED'
  const stillWorking = uploaded && (extraction.isPending || (processing && PENDING_STATUSES.has(processing)))

  return <Stack spacing={1.5}>
    <Button component="label" variant="outlined" disabled={uploading}>
      {uploading ? t('uploading') : t('uploadToAutofill', { evidence: label })}
      <input hidden type="file" accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
        aria-label={t('uploadToAutofill', { evidence: label })}
        onChange={(event) => void choose(event.target.files?.[0])} />
    </Button>
    {error && <Alert severity="error">{error}</Alert>}
    {stillWorking && <Stack direction="row" role="status" sx={{ gap: 1, alignItems: 'center' }}>
      <CircularProgress size={16} /><Typography variant="body2">{t('extractionProcessing')}</Typography>
    </Stack>}
    {failed && <Typography variant="body2" color="text.secondary">{t('extractionFailedNote')}</Typography>}
    {complete && extraction.data?.fields && !applied && <Paper variant="outlined" sx={{ p: 2 }}>
      <Typography component="h3" variant="subtitle2" sx={{ mb: 1 }}>{t('extractionFoundHeading')}</Typography>
      <Stack component="dl" sx={{ m: 0, mb: 1.5 }}>
        {fields.filter((item) => extraction.data?.fields?.[item.key]).map((item) =>
          <Field key={item.key} label={item.label} value={String(extraction.data?.fields?.[item.key])} />)}
      </Stack>
      <Button variant="contained" onClick={() => {
        if (extraction.data?.fields) { onApply(extraction.data.fields); setApplied(true) }
      }}>{t('applyExtractedFields')}</Button>
    </Paper>}
    {applied && <Alert severity="success">{t('extractionAppliedNote')}</Alert>}
  </Stack>
}
