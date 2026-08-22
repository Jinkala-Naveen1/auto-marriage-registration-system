import { Button, Divider, Stack, TextField, Typography } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useFieldArray, useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { witnessesSchema } from './applicationSchemas'
import { StepActions } from './StepActions'

type Witness = z.infer<typeof witnessesSchema>[number]
const formSchema = z.object({ witnesses: witnessesSchema })

function newWitness(): Witness {
  return { id: crypto.randomUUID(), legalName: '', mobileNumber: '', identity: { type: '', value: '' }, address: {} }
}

export function WitnessesStep({ value, onSave, onPrevious }: {
  value: components['schemas']['WitnessDraft'][]
  onSave: (value: Witness[]) => Promise<void>
  onPrevious: () => void
}) {
  const { control, register, handleSubmit, formState: { errors, isSubmitting } } = useForm<{ witnesses: Witness[] }>({
    resolver: zodResolver(formSchema), defaultValues: { witnesses: value as Witness[] },
  })
  const { fields, append, remove } = useFieldArray({ control, name: 'witnesses' })
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void handleSubmit(({ witnesses }) => onSave(witnesses))(event)}>
    <Typography>Provide at least two witnesses.</Typography>
    {fields.map((field, index) => <Stack component="fieldset" spacing={2} key={field.id} sx={{ border: 0, p: 0, m: 0 }}>
      <Typography component="legend" variant="h6">Witness {index + 1}</Typography>
      <input type="hidden" {...register(`witnesses.${index}.id`)} />
      <TextField label={`Witness ${index + 1} legal name`} error={Boolean(errors.witnesses?.[index]?.legalName)} helperText={errors.witnesses?.[index]?.legalName && 'This field is required'} {...register(`witnesses.${index}.legalName`)} />
      <TextField label={`Witness ${index + 1} mobile number`} slotProps={{ htmlInput: { inputMode: 'tel' } }} error={Boolean(errors.witnesses?.[index]?.mobileNumber)} helperText={errors.witnesses?.[index]?.mobileNumber && 'Mobile number must contain 10 digits'} {...register(`witnesses.${index}.mobileNumber`)} />
      {fields.length > 2 && index >= 2 && <Button type="button" color="error" onClick={() => remove(index)}>Remove witness {index + 1}</Button>}
      <Divider />
    </Stack>)}
    <Button type="button" onClick={() => append(newWitness())}>Add witness</Button>
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
