import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { ClientPage } from './features/clients/ClientPage'
import { HomePage } from './pages/HomePage'

export const routes: RouteObject[] = [
  {
    path: '/',
    Component: Layout,
    children: [
      { index: true, Component: HomePage },
      { path: 'clients/:clientId', Component: ClientPage },
    ],
  },
]
