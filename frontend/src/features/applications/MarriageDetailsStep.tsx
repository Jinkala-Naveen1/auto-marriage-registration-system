import { Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import type { ApplicationService, ExtractedFields } from '../../api/applicationModels'
import { marriageSchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { DocumentExtractionUploader } from './DocumentExtractionUploader'
import { useTranslation } from 'react-i18next'

type Values = z.infer<typeof marriageSchema>

export function MarriageDetailsStep({ value, onSave, onPrevious, applications, applicationId }: {
  value: components['schemas']['MarriageDetailsDraft']
  onSave: (value: Values) => Promise<void>
  onPrevious: () => void
  applications: ApplicationService
  applicationId: string
}) {
  const { t } = useTranslation()
  const { register, handleSubmit, setValue, getValues, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(marriageSchema),
    defaultValues: { marriageDate: value.marriageDate ?? '', place: value.place ?? '', venue: value.venue ?? '', category: value.category ?? '', jurisdiction: value.jurisdiction ?? '' },
  })
  const help = (error: unknown) => error ? t('invalidField') : undefined
  const applyExtractedFields = (fields: ExtractedFields) => {
    if (fields.marriageDate && !getValues('marriageDate')) setValue('marriageDate', fields.marriageDate)
    if (fields.venue && !getValues('venue')) setValue('venue', fields.venue)
    if (fields.place && !getValues('place')) setValue('place', fields.place)
  }
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void handleSubmit(onSave)(event)}>
    <DocumentExtractionUploader applications={applications} applicationId={applicationId}
      evidenceType="MARRIAGE_EVIDENCE" label={t('marriageEvidence')} onApply={applyExtractedFields}
      fields={[
        { key: 'marriageDate', label: t('marriageDate') },
        { key: 'venue', label: t('marriageVenue') },
        { key: 'place', label: t('marriagePlace') },
      ]} />
    <TextField label={t('marriageDate')} type="date" slotProps={{ inputLabel: { shrink: true } }} error={Boolean(errors.marriageDate)} helperText={help(errors.marriageDate)} {...register('marriageDate')} />
    <TextField label={t('marriagePlace')} error={Boolean(errors.place)} helperText={help(errors.place)} {...register('place')} />
    <TextField label={t('marriageVenue')} error={Boolean(errors.venue)} helperText={help(errors.venue)} {...register('venue')} />
    <TextField label={t('marriageCategory')} {...register('category')} />
    <TextField label={t('marriageJurisdiction')} {...register('jurisdiction')} />
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
