import { http, HttpResponse } from 'msw'
import type { ClientSummary, Page } from '../api/clients'
import { clients, visitsByClient } from './fixtures'

const PAGE_SIZE = 20

/** Keyset paging over an already-sorted list: the cursor is the id of the last item seen. */
function pageOf<T extends { id: string }>(items: T[], cursor: string | null): Page<T> {
  const start = cursor ? items.findIndex((item) => item.id === cursor) + 1 : 0
  const slice = items.slice(start, start + PAGE_SIZE)
  const hasMore = start + PAGE_SIZE < items.length
  return { items: slice, nextCursor: hasMore ? slice[slice.length - 1].id : null }
}

const notFound = () =>
  HttpResponse.json(
    { type: 'about:blank', title: 'Not Found', status: 404, detail: 'Client not found' },
    { status: 404, headers: { 'Content-Type': 'application/problem+json' } },
  )

/** API handlers shared by the dev mock worker and component tests. */
export const handlers = [
  http.get('*/api/public/info', () => HttpResponse.json({ name: 'salon-service', status: 'ok' })),

  http.get('*/api/clients', ({ request }) => {
    const params = new URL(request.url).searchParams
    const search = params.get('q')?.trim().toLowerCase() ?? ''
    const summaries: ClientSummary[] = clients
      .filter((c) => c.fullName.toLowerCase().includes(search))
      .sort((a, b) => a.fullName.localeCompare(b.fullName))
      .map((c) => ({
        id: c.id,
        fullName: c.fullName,
        lastVisitAt: visitsByClient[c.id]?.[0]?.visitedAt ?? null,
      }))
    return HttpResponse.json(pageOf(summaries, params.get('cursor')))
  }),

  http.get('*/api/clients/:clientId', ({ params }) => {
    const client = clients.find((c) => c.id === params.clientId)
    return client ? HttpResponse.json(client) : notFound()
  }),

  http.get('*/api/clients/:clientId/visits', ({ params, request }) => {
    const client = clients.find((c) => c.id === params.clientId)
    if (!client) return notFound()
    const cursor = new URL(request.url).searchParams.get('cursor')
    return HttpResponse.json(pageOf(visitsByClient[client.id] ?? [], cursor))
  }),
]
