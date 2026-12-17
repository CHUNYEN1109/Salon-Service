import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'

/** Mock API in the browser, for `npm run dev:mock` only (see main.tsx). */
export const worker = setupWorker(...handlers)
