import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { ids } from '../../mocks/fixtures'
import { renderRoute } from '../../test/render'

describe('Visit form', () => {
  it('adds a visit, then offers to add photos to it', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}/visits/new`)

    await user.clear(await screen.findByLabelText('Date'))
    await user.type(screen.getByLabelText('Date'), '2026-12-16')
    await user.selectOptions(screen.getByLabelText('Stylist'), 'Sam')
    await user.type(screen.getByLabelText(/^Style/), 'Gloss and blow-dry')
    await user.click(screen.getByLabelText('Styling'))
    await user.click(screen.getByRole('button', { name: 'Add visit' }))

    expect(await screen.findByText(/Visit added. Add before and after photos/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Photos' })).toBeInTheDocument()

    const file = new File(['x'], 'after.png', { type: 'image/png' })
    await user.selectOptions(screen.getByLabelText('Photo type'), 'AFTER')
    await user.upload(screen.getByLabelText('Upload photo'), file)
    expect(await screen.findByRole('img', { name: 'After photo' })).toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Back' }))
    expect(await screen.findByRole('heading', { level: 2, name: 'Gloss and blow-dry' })).toBeInTheDocument()
    expect(screen.getByText(/Latest visit, 16 December 2026, with Sam/)).toBeInTheDocument()
  })

  it('edits a visit from the client page', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.priya}`)

    await user.click(await screen.findByRole('link', { name: 'Edit this visit' }))
    const style = await screen.findByLabelText(/^Style/)
    expect(style).toHaveValue('Balayage refresh and trim')
    await user.clear(style)
    await user.type(style, 'Balayage refresh')
    await user.click(screen.getByRole('button', { name: 'Save visit' }))

    expect(await screen.findByRole('heading', { level: 2, name: 'Balayage refresh' })).toBeInTheDocument()
  })

  it('deletes a visit after confirming', async () => {
    const user = userEvent.setup()
    renderRoute(`/clients/${ids.ava}/visits/0193a1c3-0000-7000-8000-000000000201`)

    await user.click(await screen.findByRole('button', { name: 'Delete visit' }))
    await user.click(screen.getByRole('button', { name: 'Delete visit' }))

    expect(await screen.findByText(/No visits recorded yet/)).toBeInTheDocument()
  })
})
