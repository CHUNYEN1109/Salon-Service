import type { ReactNode } from 'react'

/* Shared form pieces, so every form in the app looks and behaves the same. */

export const buttonPrimary =
  'inline-flex min-h-12 items-center justify-center rounded-full bg-cherry px-7 font-bold text-white no-underline hover:bg-cherry-dark disabled:opacity-60'
export const buttonSecondary =
  'inline-flex min-h-12 items-center justify-center rounded-full border-2 border-ink px-6 font-bold text-ink no-underline hover:bg-blush-deep disabled:opacity-60'
export const buttonQuiet =
  'inline-flex min-h-11 items-center justify-center rounded-full px-4 font-bold text-mauve no-underline hover:bg-blush-deep hover:text-ink disabled:opacity-60'
export const buttonDanger =
  'inline-flex min-h-12 items-center justify-center rounded-full bg-cherry-dark px-6 font-bold text-white hover:bg-ink disabled:opacity-60'
export const inputClass =
  'min-h-12 w-full rounded-xl border border-rose-line bg-white px-3 text-base font-normal text-ink placeholder:text-mauve/70'

/** A labelled field with optional hint and the server's validation message for it. */
export function Field({
  label,
  hint,
  error,
  children,
}: {
  label: string
  hint?: ReactNode
  error?: string
  children: ReactNode
}) {
  return (
    <label className="flex flex-col gap-1.5">
      <span className="font-bold">{label}</span>
      {children}
      {hint && <span className="text-[15px] leading-snug text-mauve">{hint}</span>}
      {error && <span className="text-[15px] text-cherry-dark">{error}</span>}
    </label>
  )
}
