import { Button, Stack } from '@mui/material'

export function StepActions({ pending, onPrevious, submitLabel = 'Save and continue' }: {
  pending: boolean
  onPrevious?: () => void
  submitLabel?: string
}) {
  return <Stack direction={{ xs: 'column-reverse', sm: 'row' }} sx={{ justifyContent: 'space-between', gap: 2 }}>
    {onPrevious ? <Button type="button" onClick={onPrevious}>Previous</Button> : <span />}
    <Button type="submit" variant="contained" disabled={pending}>{pending ? 'Saving…' : submitLabel}</Button>
  </Stack>
}
