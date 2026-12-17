import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { ApiError, setAccessTokenProvider } from './api/client'
import { StaffGate } from './auth/StaffGate'
import './index.css'
import { routes } from './routes'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Retry network and server errors, never 4xx answers like "not found".
      retry: (failureCount, error) =>
        !(error instanceof ApiError && error.status < 500) && failureCount < 3,
    },
  },
})
const router = createBrowserRouter(routes)
const mockMode = import.meta.env.DEV && import.meta.env.MODE === 'mock'

/**
 * Staff sign in through OIDC (Keycloak locally). `npm run dev:mock` instead serves the API from
 * src/mocks with a pretend signed-in stylist, for working without the backend.
 */
async function signInLayer(): Promise<(children: ReactNode) => ReactNode> {
  if (mockMode) {
    const { worker } = await import('./mocks/browser')
    await worker.start({ onUnhandledFrame: 'bypass' })
    return (children) => <StaffGate>{children}</StaffGate>
  }
  const [{ createUserManager }, { SignIn }] = await Promise.all([import('./auth/oidc'), import('./auth/SignIn')])
  const userManager = createUserManager()
  setAccessTokenProvider(async () => (await userManager.getUser())?.access_token ?? null)
  return (children) => <SignIn userManager={userManager}>{children}</SignIn>
}

const withSignIn = await signInLayer()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      {withSignIn(<RouterProvider router={router} />)}
    </QueryClientProvider>
  </StrictMode>,
)
