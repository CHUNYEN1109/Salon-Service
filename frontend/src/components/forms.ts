import type { FieldError } from '../api/client'

/** The server's validation message for one field, if any. */
export function fieldError(errors: FieldError[], field: string) {
  return errors.find((e) => e.field === field)?.message
}

/** Empty strings become null so optional fields are cleared rather than saved blank. */
export function orNull(value: string) {
  const trimmed = value.trim()
  return trimmed ? trimmed : null
}
