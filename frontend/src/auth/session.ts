import { createContext, useContext } from 'react'

/** What the rest of the app needs from the sign-in layer. */
export type Session = { signOut: () => void }

export const SessionContext = createContext<Session>({ signOut: () => {} })

export function useSession() {
  return useContext(SessionContext)
}
