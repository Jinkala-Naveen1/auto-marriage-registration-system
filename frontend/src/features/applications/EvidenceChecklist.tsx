import { Alert, Button, Stack, TextField, Typography } from '@mui/material'
import { useState } from 'react'
import { EVIDENCE_TYPES, type EvidenceItem, type EvidenceType } from '../../api/applicationModels'

const LABELS: Record<EvidenceType, string> = {
  BRIDE_IDENTITY: 'Bride identity', GROOM_IDENTITY: 'Groom identity',
  BRIDE_AGE_PROOF: 'Bride age proof', GROOM_AGE_PROOF: 'Groom age proof',
  ADDRESS_PROOF: 'Address proof', MARRIAGE_EVIDENCE: 'Marriage evidence',
}
const SAFE_FILENAME = /^[A-Za-z0-9][A-Za-z0-9._() -]{0,119}$/

export function EvidenceChecklist({ items, onSave }: {
  items: EvidenceItem[]
  onSave: (type: EvidenceType, filename: string, expectedVersion: number) => Promise<void>
}) {
  const initial = Object.fromEntries(EVIDENCE_TYPES.map((type) => [type, items.find((item) => item.type === type)?.originalFilename ?? ''])) as Record<EvidenceType, string>
  const [filenames, setFilenames] = useState(initial)
  const [errors, setErrors] = useState<Partial<Record<EvidenceType, string>>>({})
  const [saving, setSaving] = useState<EvidenceType>()
  const save = async (type: EvidenceType) => {
    const filename = filenames[type].trim()
    if (!SAFE_FILENAME.test(filename) || filename.includes('..')) {
      setErrors((value) => ({ ...value, [type]: 'Enter a filename only; paths and URLs are not allowed.' }))
      return
    }
    setErrors((value) => ({ ...value, [type]: undefined }))
    setSaving(type)
    try { await onSave(type, filename, items.find((item) => item.type === type)?.version ?? 0) }
    catch { setErrors((value) => ({ ...value, [type]: 'Unable to save this evidence metadata. Try again.' })) }
    finally { setSaving(undefined) }
  }
  return <Stack spacing={3}>
    <Alert severity="info"><strong>Demo only—no file is uploaded.</strong> Enter the filename shown on your document.</Alert>
    {EVIDENCE_TYPES.map((type) => <Stack key={type} direction={{ xs: 'column', sm: 'row' }} sx={{ gap: 2, alignItems: { sm: 'flex-start' } }}>
      <TextField fullWidth label={`${LABELS[type]} filename`} value={filenames[type]}
        onChange={(event) => setFilenames((value) => ({ ...value, [type]: event.target.value }))}
        error={Boolean(errors[type])} helperText={errors[type] ?? (items.some((item) => item.type === type) ? 'Saved' : 'Required before submission')} />
      <Button variant="outlined" disabled={saving === type} onClick={() => void save(type)}>{saving === type ? 'Saving…' : `Save ${LABELS[type]}`}</Button>
    </Stack>)}
    <Typography variant="caption">Only validated filenames and backend-generated opaque references are stored.</Typography>
  </Stack>
}
