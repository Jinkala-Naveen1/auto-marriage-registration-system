import { Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { marriageSchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { useTranslation } from 'react-i18next'

type Values = z.infer<typeof marriageSchema>

export function MarriageDetailsStep({ value, onSave, onPrevious }: {
  value: components['schemas']['MarriageDetailsDraft']
  onSave: (value: Values) => Promise<void>
  onPrevious: () => void
}) {
  const { t } = useTranslation()
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(marriageSchema),
    defaultValues: { marriageDate: value.marriageDate ?? '', place: value.place ?? '', venue: value.venue ?? '', category: value.category ?? '', jurisdiction: value.jurisdiction ?? '' },
  })
  const help = (error: unknown) => error ? t('invalidField') : undefined
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void handleSubmit(onSave)(event)}>
    <TextField label={t('marriageDate')} type="date" slotProps={{ inputLabel: { shrink: true } }} error={Boolean(errors.marriageDate)} helperText={help(errors.marriageDate)} {...register('marriageDate')} />
    <TextField label={t('marriagePlace')} error={Boolean(errors.place)} helperText={help(errors.place)} {...register('place')} />
    <TextField label={t('marriageVenue')} error={Boolean(errors.venue)} helperText={help(errors.venue)} {...register('venue')} />
    <TextField label={t('marriageCategory')} {...register('category')} />
    <TextField label={t('marriageJurisdiction')} {...register('jurisdiction')} />
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
