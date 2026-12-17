import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import type { Page, Visit } from '../../api/clients'
import { ids, visitsByClient } from '../../mocks/fixtures'
import { server } from '../../test/server'
import { renderRoute } from '../../test/render'

describe('ClientPage', () => {
  it('shows the latest visit with before and after photos, then earlier visits as photos', async () => {
    renderRoute(`/clients/${ids.priya}`)

    expect(await screen.findByRole('heading', { level: 1, name: 'Priya Nair' })).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Balayage refresh and trim' })).toBeInTheDocument()
    expect(screen.getByText(/Toner 9\.1 \+ 9\.12/)).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'Before photo, 2 December 2026' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'After photo, 2 December 2026' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'Root touch-up, 14 October 2026' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Photos' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('switches the history to a table with one row per visit', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}`)

    await user.click(await screen.findByRole('button', { name: 'Table' }))

    const table = screen.getByRole('table')
    expect(within(table).getAllByRole('rowheader')).toHaveLength(4)
    expect(within(table).getByText('Former staff')).toBeInTheDocument()
  })

  it('hides photos and the photo view when the client has not given photo consent', async () => {
    renderRoute(`/clients/${ids.grace}`)

    expect(await screen.findByRole('heading', { name: 'Gloss and trim' })).toBeInTheDocument()
    expect(screen.getByText(/No photo consent yet/)).toBeInTheDocument()
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Photos' })).not.toBeInTheDocument()
    expect(screen.getByRole('table')).toBeInTheDocument()
  })

  it('invites recording a visit when there are none', async () => {
    renderRoute(`/clients/${ids.marcus}`)

    expect(await screen.findByText(/No visits recorded yet/)).toBeInTheDocument()
  })

  it('says the client was not found for an unknown or other-salon id', async () => {
    renderRoute('/clients/0193a1c2-0000-7000-8000-0000000000ff')

    expect(await screen.findByRole('heading', { name: 'Client not found' })).toBeInTheDocument()
  })

  it('loads older visits a page at a time', async () => {
    const [first, ...rest] = visitsByClient[ids.priya]
    server.use(
      http.get('*/api/clients/:clientId/visits', ({ request }) => {
        const cursor = new URL(request.url).searchParams.get('cursor')
        const page: Page<Visit> = cursor
          ? { items: rest, nextCursor: null }
          : { items: [first], nextCursor: first.id }
        return HttpResponse.json(page)
      }),
    )
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}?view=table`)

    const table = await screen.findByRole('table')
    expect(within(table).getAllByRole('rowheader')).toHaveLength(1)

    await user.click(screen.getByRole('button', { name: 'Show older visits' }))

    expect(await within(table).findAllByRole('rowheader')).toHaveLength(4)
    expect(screen.queryByRole('button', { name: 'Show older visits' })).not.toBeInTheDocument()
  })
})
