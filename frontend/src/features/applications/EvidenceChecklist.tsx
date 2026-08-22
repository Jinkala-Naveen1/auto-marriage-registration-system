import { Alert, Button, Stack, TextField, Typography } from '@mui/material'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { EVIDENCE_TYPES, type EvidenceItem, type EvidenceType } from '../../api/applicationModels'

const LABEL_KEYS: Record<EvidenceType, string> = {
  BRIDE_IDENTITY: 'brideIdentity', GROOM_IDENTITY: 'groomIdentity',
  BRIDE_AGE_PROOF: 'brideAgeProof', GROOM_AGE_PROOF: 'groomAgeProof',
  ADDRESS_PROOF: 'addressProof', MARRIAGE_EVIDENCE: 'marriageEvidence',
}
const SAFE_FILENAME = /^[A-Za-z0-9][A-Za-z0-9._() -]{0,119}$/

export function EvidenceChecklist({ items, onSave }: {
  items: EvidenceItem[]
  onSave: (type: EvidenceType, filename: string, expectedVersion: number) => Promise<void>
}) {
  const { t } = useTranslation()
  const initial = Object.fromEntries(EVIDENCE_TYPES.map((type) => [type, items.find((item) => item.type === type)?.originalFilename ?? ''])) as Record<EvidenceType, string>
  const [filenames, setFilenames] = useState(initial)
  const [errors, setErrors] = useState<Partial<Record<EvidenceType, string>>>({})
  const [saving, setSaving] = useState<EvidenceType>()
  const save = async (type: EvidenceType) => {
    const filename = filenames[type].trim()
    if (!SAFE_FILENAME.test(filename) || filename.includes('..')) {
      setErrors((value) => ({ ...value, [type]: t('filenameInvalid') }))
      return
    }
    setErrors((value) => ({ ...value, [type]: undefined }))
    setSaving(type)
    try { await onSave(type, filename, items.find((item) => item.type === type)?.version ?? 0) }
    catch { setErrors((value) => ({ ...value, [type]: t('evidenceSaveError') })) }
    finally { setSaving(undefined) }
  }
  return <Stack spacing={3}>
    <Alert severity="info">{t('demoEvidence')}</Alert>
    {EVIDENCE_TYPES.map((type) => <Stack key={type} direction={{ xs: 'column', sm: 'row' }} sx={{ gap: 2, alignItems: { sm: 'flex-start' } }}>
      <TextField fullWidth label={t('filename', { evidence: t(LABEL_KEYS[type]) })} value={filenames[type]}
        onChange={(event) => setFilenames((value) => ({ ...value, [type]: event.target.value }))}
        error={Boolean(errors[type])} helperText={errors[type] ?? (items.some((item) => item.type === type) ? t('saved') : t('evidenceRequired'))} />
      <Button variant="outlined" disabled={saving === type} onClick={() => void save(type)}>{saving === type ? t('saving') : t('saveEvidence', { evidence: t(LABEL_KEYS[type]) })}</Button>
    </Stack>)}
    <Typography variant="caption">{t('evidencePrivacy')}</Typography>
  </Stack>
}
