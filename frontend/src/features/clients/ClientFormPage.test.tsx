import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { ids } from '../../mocks/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

describe('Client form', () => {
  it('adds a client and opens their page', async () => {
    const user = userEvent.setup()
    renderRoute('/clients/new')

    await user.type(screen.getByLabelText('Full name'), 'Nadia Haddad')
    await user.selectOptions(screen.getByLabelText('Hair type (optional)'), 'CURLY')
    await user.click(screen.getByLabelText(/The client agrees to photos/))
    await user.click(screen.getByRole('button', { name: 'Add client' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Nadia Haddad' })).toBeInTheDocument()
    expect(screen.getByText(/Curly hair/)).toBeInTheDocument()
    expect(within(screen.getByRole('navigation', { name: 'Clients' })).getByText('Nadia Haddad')).toBeInTheDocument()
  })

  it("shows the server's message next to the field it is about", async () => {
    server.use(
      http.post('*/api/clients', () =>
        HttpResponse.json(
          { status: 400, detail: 'Invalid request', errors: [{ field: 'email', message: 'must be a well-formed email address' }] },
          { status: 400 },
        ),
      ),
    )
    const user = userEvent.setup()
    renderRoute('/clients/new')

    await user.type(screen.getByLabelText('Full name'), 'Nadia Haddad')
    await user.type(screen.getByLabelText('Email (optional)'), 'nadia@')
    await user.click(screen.getByRole('button', { name: 'Add client' }))

    expect(await screen.findByText('must be a well-formed email address')).toBeInTheDocument()
  })

  it('warns that withdrawing photo consent deletes photos, and hides them after saving', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}/edit`)

    await user.click(await screen.findByLabelText(/The client agrees to photos/))
    expect(screen.getByRole('alert')).toHaveTextContent("permanently delete all of this client's photos")
    await user.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(await screen.findByText(/No photo consent yet/)).toBeInTheDocument()
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
  })

  it('deletes a client only after confirming', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.ava}/edit`)

    await user.click(await screen.findByRole('button', { name: 'Delete client' }))
    await user.click(screen.getByRole('button', { name: 'Delete Ava Thompson' }))

    expect(await screen.findByRole('heading', { name: 'Client hairstyle history' })).toBeInTheDocument()
    const sidebar = screen.getByRole('navigation', { name: 'Clients' })
    await within(sidebar).findByText('Priya Nair')
    expect(within(sidebar).queryByText('Ava Thompson')).not.toBeInTheDocument()
  })
})
