import type { ReactNode } from 'react'

/** Full-page message shown before the app itself (signing in, setting up a salon). */
export function Splash({ children }: { children: ReactNode }) {
  return (
    <main className="flex min-h-screen items-center justify-center bg-blush px-6 font-sans text-ink">
      <div className="flex max-w-md flex-col gap-5">{children}</div>
    </main>
  )
}
