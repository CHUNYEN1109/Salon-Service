import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { ids } from '../../mocks/fixtures'
import { server } from '../../test/server'
import { renderRoute } from '../../test/render'

describe('ClientSidebar', () => {
  it('lists clients by name with their last visit, linking to each history', async () => {
    renderRoute('/')

    const nav = screen.getByRole('navigation', { name: 'Clients' })
    const priya = await within(nav).findByRole('link', { name: /Priya Nair/ })
    expect(priya).toHaveAttribute('href', `/clients/${ids.priya}`)
    expect(priya).toHaveTextContent('2 Dec 2026')
    expect(within(nav).getByRole('link', { name: /Marcus Okafor/ })).toHaveTextContent('No visits')
  })

  it('searches by name', async () => {
    const user = userEvent.setup()
    renderRoute('/')
    const nav = screen.getByRole('navigation', { name: 'Clients' })
    await within(nav).findByRole('link', { name: /Priya Nair/ })

    await user.type(within(nav).getByLabelText('Search clients'), 'lei')

    expect(await within(nav).findByRole('link', { name: /Leila Haddad/ })).toBeInTheDocument()
    expect(within(nav).queryByRole('link', { name: /Priya Nair/ })).not.toBeInTheDocument()
  })

  it('says when no client matches', async () => {
    const user = userEvent.setup()
    renderRoute('/')
    const nav = screen.getByRole('navigation', { name: 'Clients' })
    await within(nav).findByRole('link', { name: /Priya Nair/ })

    await user.type(within(nav).getByLabelText('Search clients'), 'zzz')

    expect(await within(nav).findByText('No clients match "zzz".')).toBeInTheDocument()
  })

  it('marks the open client as the current page', async () => {
    renderRoute(`/clients/${ids.leila}`)

    const nav = screen.getByRole('navigation', { name: 'Clients' })
    expect(await within(nav).findByRole('link', { name: /Leila Haddad/ })).toHaveAttribute(
      'aria-current',
      'page',
    )
  })

  it('shows an error when the list cannot load', async () => {
    server.use(http.get('*/api/clients', () => new HttpResponse(null, { status: 500 })))
    renderRoute('/')

    expect(await screen.findByText(/Couldn't load clients/)).toBeInTheDocument()
  })
})
