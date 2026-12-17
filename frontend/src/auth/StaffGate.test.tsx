import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { me } from '../mocks/fixtures'
import { server } from '../test/server'
import { StaffGate } from './StaffGate'

function renderGate() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={queryClient}>
      <StaffGate>
        <p>Client history</p>
      </StaffGate>
    </QueryClientProvider>,
  )
}

describe('StaffGate', () => {
  it('lets active staff in', async () => {
    renderGate()
    expect(await screen.findByText('Client history')).toBeInTheDocument()
  })

  it('offers to create a salon to someone with no staff membership', async () => {
    let member = false
    server.use(
      http.get('*/api/me', () =>
        member ? HttpResponse.json(me) : HttpResponse.json({ status: 403, detail: 'Not a member' }, { status: 403 }),
      ),
      http.post('*/api/onboarding/salon', async ({ request }) => {
        expect(await request.json()).toEqual({ name: 'Rosehip Hair' })
        member = true
        return HttpResponse.json(me, { status: 201 })
      }),
    )
    const user = userEvent.setup()
    renderGate()

    expect(await screen.findByRole('heading', { name: 'Set up your salon' })).toBeInTheDocument()
    expect(screen.queryByText('Client history')).not.toBeInTheDocument()
    await user.type(screen.getByLabelText('Salon name'), 'Rosehip Hair')
    await user.click(screen.getByRole('button', { name: 'Create salon' }))

    expect(await screen.findByText('Client history')).toBeInTheDocument()
  })

  it('shows nothing of the app when the API is unreachable', async () => {
    server.use(http.get('*/api/me', () => HttpResponse.error()))
    renderGate()

    expect(await screen.findByRole('alert')).toHaveTextContent("Couldn't reach the salon service")
    expect(screen.queryByText('Client history')).not.toBeInTheDocument()
  })
})
