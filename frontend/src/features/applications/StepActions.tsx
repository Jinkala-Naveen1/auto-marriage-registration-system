import { Button, Stack } from '@mui/material'
import { useTranslation } from 'react-i18next'

export function StepActions({ pending, onPrevious, submitLabel }: {
  pending: boolean
  onPrevious?: () => void
  submitLabel?: string
}) {
  const { t } = useTranslation()
  return <Stack direction={{ xs: 'column-reverse', sm: 'row' }} sx={{ justifyContent: 'space-between', gap: 2 }}>
    {onPrevious ? <Button type="button" onClick={onPrevious}>{t('previous')}</Button> : <span />}
    <Button type="submit" variant="contained" disabled={pending}>{pending ? t('saving') : (submitLabel ?? t('saveContinue'))}</Button>
  </Stack>
}
