import { Alert, Button, Chip, Paper, Stack, Typography } from '@mui/material'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { EVIDENCE_TYPES, type EvidenceItem, type EvidenceType } from '../../api/applicationModels'

const LABEL_KEYS: Record<EvidenceType, string> = {
  BRIDE_IDENTITY: 'brideIdentity', GROOM_IDENTITY: 'groomIdentity',
  BRIDE_AGE_PROOF: 'brideAgeProof', GROOM_AGE_PROOF: 'groomAgeProof',
  ADDRESS_PROOF: 'addressProof', MARRIAGE_EVIDENCE: 'marriageEvidence',
}
const ACCEPTED_TYPES = ['application/pdf', 'image/jpeg', 'image/png']
const MAXIMUM_BYTES = 10 * 1024 * 1024

export function EvidenceChecklist({ items, onUpload }: {
  items: EvidenceItem[]
  onUpload: (type: EvidenceType, file: File, expectedVersion: number) => Promise<void>
}) {
  const { t } = useTranslation()
  const [files, setFiles] = useState<Partial<Record<EvidenceType, File>>>({})
  const [errors, setErrors] = useState<Partial<Record<EvidenceType, string>>>({})
  const [uploading, setUploading] = useState<EvidenceType>()

  const choose = (type: EvidenceType, file?: File) => {
    if (!file) return
    if (!ACCEPTED_TYPES.includes(file.type)) {
      setFiles((value) => ({ ...value, [type]: undefined }))
      setErrors((value) => ({ ...value, [type]: t('documentTypeInvalid') }))
      return
    }
    if (file.size > MAXIMUM_BYTES) {
      setFiles((value) => ({ ...value, [type]: undefined }))
      setErrors((value) => ({ ...value, [type]: t('documentTooLarge') }))
      return
    }
    setFiles((value) => ({ ...value, [type]: file }))
    setErrors((value) => ({ ...value, [type]: undefined }))
  }

  const upload = async (type: EvidenceType) => {
    const file = files[type]
    if (!file) return
    setUploading(type)
    try {
      await onUpload(type, file, items.find((item) => item.type === type)?.version ?? 0)
      setFiles((value) => ({ ...value, [type]: undefined }))
    } catch {
      setErrors((value) => ({ ...value, [type]: t('documentUploadError') }))
    } finally {
      setUploading(undefined)
    }
  }

  return <Stack spacing={2}>
    <Alert severity="info">{t('documentUploadHelp')}</Alert>
    {EVIDENCE_TYPES.map((type) => {
      const uploaded = items.find((item) => item.type === type)
      const selected = files[type]
      const label = t(LABEL_KEYS[type])
      const inputLabel = uploaded ? t('chooseReplacementDocument', { evidence: label }) : t('chooseDocument', { evidence: label })
      return <Paper key={type} variant="outlined" sx={{ p: 2 }}>
        <Stack spacing={1.5}>
          <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ justifyContent: 'space-between', gap: 1 }}>
            <Typography component="h3" variant="subtitle1">{label}</Typography>
            <Chip size="small" color={uploaded ? 'success' : 'default'} label={uploaded ? t('uploaded') : t('required')} />
          </Stack>
          {uploaded && <Typography variant="body2">{uploaded.originalFilename}</Typography>}
          {selected && <Typography variant="body2">{selected.name}</Typography>}
          {errors[type] && <Alert severity="error">{errors[type]}</Alert>}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
            <Button component="label" variant="outlined" disabled={uploading === type}>
              {uploaded ? t('replaceFile') : t('chooseFile')}
              <input hidden type="file" accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                aria-label={inputLabel} onChange={(event) => choose(type, event.target.files?.[0])} />
            </Button>
            <Button variant="contained" disabled={!selected || uploading === type} onClick={() => void upload(type)}>
              {uploading === type ? t('uploading') : t('uploadDocument', { evidence: label })}
            </Button>
          </Stack>
        </Stack>
      </Paper>
    })}
    <Typography variant="caption">{t('documentPrivacy')}</Typography>
  </Stack>
}
