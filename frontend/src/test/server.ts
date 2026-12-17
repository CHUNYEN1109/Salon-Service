import { setupServer } from 'msw/node'
import { handlers } from '../mocks/handlers'

/** Default API handlers for component tests; override per test with server.use(...). */
export const server = setupServer(...handlers)
