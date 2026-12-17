import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { server } from '../test/server'
import { renderRoute } from '../test/render'

describe('HomePage', () => {
  it('shows backend status when the API is up', async () => {
    renderRoute('/')
    expect(screen.getByRole('heading', { name: /client hairstyle history/i })).toBeInTheDocument()
    expect(await screen.findByText('Backend: ok')).toBeInTheDocument()
  })

  it('shows an error when the API is down', async () => {
    server.use(http.get('*/api/public/info', () => new HttpResponse(null, { status: 503 })))
    renderRoute('/')
    expect(await screen.findByText('Backend unreachable')).toBeInTheDocument()
  })
})
