import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { File as NodeFile } from 'node:buffer'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { resetMockDb } from '../mocks/handlers'
import { server } from './server'

afterEach(() => {
  server.resetHandlers()
  resetMockDb()
  cleanup()
})
afterAll(() => server.close())

/*
 * Vitest can't send a jsdom FormData/File through fetch ("cannot read the bytes of a jsdom Blob").
 * Rebuild multipart bodies with Node's own classes so upload code runs unchanged in tests.
 */
const NodeFormData = (await new Response(new URLSearchParams('a=1')).formData()).constructor as typeof FormData
function withNodeMultipart(fetchImpl: typeof fetch): typeof fetch {
  return async (input, init) => {
    if (init?.body instanceof FormData) {
      const body = new NodeFormData()
      for (const [key, value] of init.body.entries()) {
      if (typeof value === 'string') {
        body.append(key, value)
      } else {
        const bytes = await value.arrayBuffer()
        body.append(key, new NodeFile([bytes], value.name, { type: value.type }))
      }
    }
    return fetchImpl(input, { ...init, body })
  }
  return fetchImpl(input, init)
  }
}

// Wrap after MSW has installed its fetch interceptor, so the converted body is what MSW sees.
beforeAll(() => {
  server.listen({ onUnhandledFrame: 'error' })
  globalThis.fetch = withNodeMultipart(globalThis.fetch)
})
