import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'

/** Default API handlers for component tests; override per test with server.use(...). */
export const handlers = [
  http.get('*/api/public/info', () => HttpResponse.json({ name: 'salon-service', status: 'ok' })),
]

export const server = setupServer(...handlers)
