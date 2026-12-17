import { useState, type FormEvent, type ReactNode } from 'react'
import { ApiError, errorMessage } from '../api/client'
import { useCreateSalon, useMe } from '../api/me'
import { useSession } from './session'
import { Splash } from './Splash'

/**
 * Lets in only people with an active staff membership. Someone signing in for the first time, with
 * no salon yet, can create one and becomes its owner.
 */
export function StaffGate({ children }: { children: ReactNode }) {
  const me = useMe()
  const { signOut } = useSession()

  if (me.isPending) {
    return <Splash>Loading your salon…</Splash>
  }
  if (me.isError) {
    if (me.error instanceof ApiError && me.error.status === 403) {
      return <CreateSalon onSignOut={signOut} />
    }
    return (
      <Splash>
        <p role="alert" className="text-lg">
          Couldn't reach the salon service. Check your connection and refresh the page.
        </p>
      </Splash>
    )
  }
  return children
}

function CreateSalon({ onSignOut }: { onSignOut: () => void }) {
  const [name, setName] = useState('')
  const createSalon = useCreateSalon()

  function submit(e: FormEvent) {
    e.preventDefault()
    if (name.trim()) createSalon.mutate(name.trim())
  }

  return (
    <Splash>
      <h1 className="font-display text-5xl leading-tight">Set up your salon</h1>
      <p className="text-lg">
        Your account isn't part of a salon yet. If you work at a salon that already uses Salon Service,
        ask its owner to add you. Otherwise, create your salon here.
      </p>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <label className="flex flex-col gap-1.5 font-bold">
          Salon name
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
            maxLength={200}
            className="h-12 rounded-xl border border-rose-line bg-white px-3 font-normal"
          />
        </label>
        {createSalon.isError && (
          <p role="alert" className="text-cherry-dark">
            {errorMessage(createSalon.error, "Couldn't create the salon. Try again.")}
          </p>
        )}
        <div className="flex flex-wrap gap-3">
          <button
            type="submit"
            disabled={createSalon.isPending}
            className="min-h-12 rounded-full bg-cherry px-7 font-bold text-white hover:bg-cherry-dark disabled:opacity-60"
          >
            {createSalon.isPending ? 'Creating…' : 'Create salon'}
          </button>
          <button type="button" onClick={onSignOut} className="min-h-12 rounded-full px-5 font-bold text-mauve">
            Sign out
          </button>
        </div>
      </form>
    </Splash>
  )
}
