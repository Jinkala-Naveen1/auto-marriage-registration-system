import { useRef, useState } from 'react'
import { Alert, Button, Chip, Dialog, DialogContent, DialogTitle, IconButton, Paper, Stack, Typography } from '@mui/material'
import CloseIcon from '@mui/icons-material/Close'
import { useTranslation } from 'react-i18next'
import type { ApplicationService, EvidenceType, SubmissionDocument } from '../../api/applicationModels'
import { formatOrFallback } from './SubmissionDetailsSections'

const LABEL_KEYS: Record<EvidenceType, string> = {
  BRIDE_IDENTITY: 'brideIdentity', GROOM_IDENTITY: 'groomIdentity',
  BRIDE_AGE_PROOF: 'brideAgeProof', GROOM_AGE_PROOF: 'groomAgeProof',
  ADDRESS_PROOF: 'addressProof', MARRIAGE_EVIDENCE: 'marriageEvidence',
}

const STATUS_KEYS: Record<SubmissionDocument['status'], string> = {
  PROVIDED: 'documentStatusProvided', ACCEPTED: 'documentStatusAccepted', CORRECTION_REQUIRED: 'correctionRequired',
}

function formatBytes(bytes: number | null): string | undefined {
  if (bytes == null) return undefined
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

function isImage(mediaType: string | null): boolean {
  return Boolean(mediaType?.startsWith('image/'))
}

function isPdf(mediaType: string | null): boolean {
  return mediaType === 'application/pdf'
}

export function SubmissionDocumentGallery({ applications, applicationId, submissionNumber, documents }: {
  applications: ApplicationService
  applicationId: string
  submissionNumber: number
  documents: SubmissionDocument[]
}) {
  const { t } = useTranslation()
  return <Stack component="section" spacing={2}>
    <Typography component="h2" variant="h5">{t('documentsHeading')}</Typography>
    <Stack spacing={2}>
      {documents.map((document) => <DocumentCard key={document.type} applications={applications}
        applicationId={applicationId} submissionNumber={submissionNumber} document={document} />)}
      {documents.length === 0 && <Typography color="text.secondary">{t('notProvided')}</Typography>}
    </Stack>
  </Stack>
}

function DocumentCard({ applications, applicationId, submissionNumber, document }: {
  applications: ApplicationService
  applicationId: string
  submissionNumber: number
  document: SubmissionDocument
}) {
  const { t } = useTranslation()
  const label = t(LABEL_KEYS[document.type])
  const [previewUrl, setPreviewUrl] = useState<string>()
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState<'preview' | 'download'>()
  const openButtonRef = useRef<HTMLButtonElement>(null)
  const supportsPreview = isImage(document.detectedMediaType) || isPdf(document.detectedMediaType)

  const preview = async () => {
    setError(undefined)
    setBusy('preview')
    // Opened synchronously, before the await below, so browsers keep treating this as a direct
    // result of the click and do not block it as an unrequested popup.
    const pdfTab = isPdf(document.detectedMediaType) ? window.open('', '_blank') : null
    if (pdfTab) pdfTab.opener = null
    try {
      const content = await applications.getSubmissionDocument(
        applicationId, submissionNumber, document.type, 'inline')
      const url = URL.createObjectURL(content.blob)
      if (pdfTab) {
        pdfTab.location.href = url
        window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
      } else {
        setPreviewUrl(url)
      }
    } catch {
      pdfTab?.close()
      setError(t('documentPreviewError'))
    } finally {
      setBusy(undefined)
    }
  }

  const closePreview = () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl)
    setPreviewUrl(undefined)
    openButtonRef.current?.focus()
  }

  const download = async () => {
    setError(undefined)
    setBusy('download')
    try {
      const content = await applications.getSubmissionDocument(
        applicationId, submissionNumber, document.type, 'attachment')
      const url = URL.createObjectURL(content.blob)
      const link = window.document.createElement('a')
      link.href = url
      link.download = content.filename
      window.document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
    } catch {
      setError(t('documentDownloadError'))
    } finally {
      setBusy(undefined)
    }
  }

  return <Paper variant="outlined" sx={{ p: 2 }}>
    <Stack spacing={1.5}>
      <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ justifyContent: 'space-between', gap: 1 }}>
        <Typography component="h3" variant="subtitle1">{label}</Typography>
        <Chip size="small" label={t(STATUS_KEYS[document.status])} />
      </Stack>
      <Stack component="dl" sx={{ m: 0 }} spacing={0.5}>
        <div><Typography component="dt" variant="body2" color="text.secondary">{t('documentFilenameLabel')}</Typography>
          <Typography component="dd" sx={{ m: 0 }}>{document.originalFilename}</Typography></div>
        <div><Typography component="dt" variant="body2" color="text.secondary">{t('documentMediaTypeLabel')}</Typography>
          <Typography component="dd" sx={{ m: 0 }}>{formatOrFallback(document.detectedMediaType, t)}</Typography></div>
        <div><Typography component="dt" variant="body2" color="text.secondary">{t('documentSizeLabel')}</Typography>
          <Typography component="dd" sx={{ m: 0 }}>{formatBytes(document.sizeBytes) ?? t('notProvided')}</Typography></div>
        {document.registrarNote && <div>
          <Typography component="dt" variant="body2" color="text.secondary">{t('registrarNoteLabel')}</Typography>
          <Typography component="dd" sx={{ m: 0 }}>{document.registrarNote}</Typography></div>}
      </Stack>
      {!supportsPreview && <Typography variant="body2" color="text.secondary">{t('previewUnavailable')}</Typography>}
      {error && <Alert severity="error">{error}</Alert>}
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
        {supportsPreview && <Button ref={openButtonRef} variant="outlined" disabled={busy === 'preview'}
          onClick={() => void preview()}>{t('previewDocument', { evidence: label })}</Button>}
        <Button variant="contained" disabled={busy === 'download'} onClick={() => void download()}>
          {t('downloadDocument', { evidence: label })}
        </Button>
      </Stack>
    </Stack>
    {previewUrl && <Dialog open onClose={closePreview} maxWidth="md" fullWidth aria-labelledby="document-preview-title">
      <DialogTitle id="document-preview-title">{label}
        <IconButton aria-label={t('closePreview')} onClick={closePreview} sx={{ position: 'absolute', right: 8, top: 8 }}>
          <CloseIcon />
        </IconButton>
      </DialogTitle>
      <DialogContent>
        <img src={previewUrl} alt={label} style={{ maxWidth: '100%', height: 'auto' }} />
      </DialogContent>
    </Dialog>}
  </Paper>
}
