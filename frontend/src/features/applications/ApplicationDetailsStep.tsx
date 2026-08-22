import { Alert, Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { applicationSchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { useTranslation } from 'react-i18next'

type Values = z.infer<typeof applicationSchema>

export function ApplicationDetailsStep({ value, onSave }: {
  value: components['schemas']['ApplicationMetadataDraft']
  onSave: (value: Values) => Promise<void>
}) {
  const { t } = useTranslation()
  const [failed, setFailed] = useState(false)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(applicationSchema),
    defaultValues: { applicationType: value.applicationType ?? 'MARRIAGE_REGISTRATION', jurisdiction: value.jurisdiction ?? '', registrationOffice: value.registrationOffice ?? '' },
  })
  const submit = handleSubmit(async (values) => { setFailed(false); try { await onSave(values) } catch { setFailed(true) } })
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void submit(event)}>
    {failed && <Alert severity="error">{t('saveError')}</Alert>}
    <TextField label={t('applicationTypeLabel')} error={Boolean(errors.applicationType)} helperText={errors.applicationType && t('requiredField')} {...register('applicationType')} />
    <TextField label={t('jurisdictionLabel')} error={Boolean(errors.jurisdiction)} helperText={errors.jurisdiction && t('requiredField')} {...register('jurisdiction')} />
    <TextField label={t('registrationOfficeLabel')} error={Boolean(errors.registrationOffice)} helperText={errors.registrationOffice && t('requiredField')} {...register('registrationOffice')} />
    <StepActions pending={isSubmitting} />
  </Stack>
}
