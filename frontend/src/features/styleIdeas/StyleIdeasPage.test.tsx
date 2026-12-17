import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { ids } from '../../mocks/fixtures'
import { renderRoute } from '../../test/render'
import { server } from '../../test/server'

describe('Style ideas', () => {
  it('asks for ideas from a photo, shows them with previews, and records the chosen style', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}/style-ideas`)

    expect(await screen.findByText('No style ideas yet. Pick a photo and ask for some.')).toBeInTheDocument()
    const photos = await screen.findAllByRole('radio')
    expect(photos[0]).toBeChecked()
    await user.type(screen.getByLabelText(/What is the client after/), 'Lower maintenance')
    await user.click(screen.getByRole('button', { name: 'Get style ideas' }))

    expect(await screen.findByText(/Claude is looking at the photo/)).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Soft layered lob' })).toBeInTheDocument()
    expect(screen.getByText('“Lower maintenance”')).toBeInTheDocument()
    expect(await screen.findByRole('img', { name: 'Preview of the client with a Long shag' })).toBeInTheDocument()

    const card = screen.getByRole('heading', { name: 'Lived-in bronde' }).closest('li')!
    await user.click(within(card).getByRole('button', { name: 'Client chose this' }))
    expect(await within(card).findByText('The client chose this style')).toBeInTheDocument()
  })

  it('uploads a new photo and selects it', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.ava}/style-ideas`)

    expect(await screen.findByText(/No photos yet/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Get style ideas' })).toBeDisabled()
    await user.upload(screen.getByLabelText('Upload a new photo'), new File(['x'], 'me.png', { type: 'image/png' }))

    expect(await screen.findByRole('radio')).toBeChecked()
    expect(screen.getByRole('button', { name: 'Get style ideas' })).toBeEnabled()
  })

  it('shows why a request failed', async () => {
    server.use(
      http.post('*/api/clients/:clientId/recommendations', () =>
        HttpResponse.json(
          { status: 429, detail: 'Your salon has used all 40 style idea requests for this month' },
          { status: 429 },
        ),
      ),
    )
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}/style-ideas`)

    await screen.findAllByRole('radio')
    await user.click(screen.getByRole('button', { name: 'Get style ideas' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('used all 40 style idea requests')
  })

  it('needs photo consent', async () => {
    renderRoute(`/clients/${ids.marcus}/style-ideas`)

    expect(await screen.findByText(/hasn't agreed to photos/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Get style ideas' })).not.toBeInTheDocument()
  })
})
