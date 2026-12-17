import type { ReactNode } from 'react'
import { AuthProvider, useAuth } from 'react-oidc-context'
import type { UserManager } from 'oidc-client-ts'
import { SessionContext } from './session'
import { Splash } from './Splash'
import { StaffGate } from './StaffGate'

/**
 * Nothing in the app renders until a staff member has signed in. The API also refuses every call
 * without a token, so this is a convenience, not the security boundary.
 */
export function SignIn({ userManager, children }: { userManager: UserManager; children: ReactNode }) {
  return (
    <AuthProvider
      userManager={userManager}
      onSigninCallback={() => window.history.replaceState({}, document.title, window.location.pathname)}
    >
      <RequireSignIn>{children}</RequireSignIn>
    </AuthProvider>
  )
}

function RequireSignIn({ children }: { children: ReactNode }) {
  const auth = useAuth()

  if (auth.isLoading || auth.activeNavigator) {
    return <Splash>Signing you in…</Splash>
  }
  if (!auth.isAuthenticated) {
    return (
      <Splash>
        <h1 className="font-display text-5xl leading-tight">Salon Service</h1>
        <p className="text-lg">For salon staff. Sign in with your salon account to see client history.</p>
        {auth.error && (
          <p role="alert" className="text-cherry-dark">
            Sign-in didn't finish. Try again.
          </p>
        )}
        <button
          type="button"
          onClick={() => void auth.signinRedirect()}
          className="min-h-12 self-start rounded-full bg-cherry px-7 font-bold text-white hover:bg-cherry-dark"
        >
          Sign in
        </button>
      </Splash>
    )
  }
  return (
    <SessionContext value={{ signOut: () => void auth.signoutRedirect() }}>
      <StaffGate>{children}</StaffGate>
    </SessionContext>
  )
}
