import { Alert, Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { applicationSchema } from './applicationSchemas'
import { StepActions } from './StepActions'

type Values = z.infer<typeof applicationSchema>

export function ApplicationDetailsStep({ value, onSave }: {
  value: components['schemas']['ApplicationMetadataDraft']
  onSave: (value: Values) => Promise<void>
}) {
  const [failed, setFailed] = useState(false)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(applicationSchema),
    defaultValues: { applicationType: value.applicationType ?? 'MARRIAGE_REGISTRATION', jurisdiction: value.jurisdiction ?? '', registrationOffice: value.registrationOffice ?? '' },
  })
  const submit = handleSubmit(async (values) => { setFailed(false); try { await onSave(values) } catch { setFailed(true) } })
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void submit(event)}>
    {failed && <Alert severity="error">Unable to save. Your entries are still here; try again.</Alert>}
    <TextField label="Application type" error={Boolean(errors.applicationType)} helperText={errors.applicationType && 'This field is required'} {...register('applicationType')} />
    <TextField label="Jurisdiction" error={Boolean(errors.jurisdiction)} helperText={errors.jurisdiction && 'This field is required'} {...register('jurisdiction')} />
    <TextField label="Registration office" error={Boolean(errors.registrationOffice)} helperText={errors.registrationOffice && 'This field is required'} {...register('registrationOffice')} />
    <StepActions pending={isSubmitting} />
  </Stack>
}
