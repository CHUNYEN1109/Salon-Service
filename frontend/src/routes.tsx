import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { ClientFormPage } from './features/clients/ClientFormPage'
import { ClientPage } from './features/clients/ClientPage'
import { VisitFormPage } from './features/clients/VisitFormPage'
import { StyleIdeasPage } from './features/styleIdeas/StyleIdeasPage'
import { HomePage } from './pages/HomePage'

export const routes: RouteObject[] = [
  {
    path: '/',
    Component: Layout,
    children: [
      { index: true, Component: HomePage },
      { path: 'clients/new', Component: ClientFormPage },
      { path: 'clients/:clientId', Component: ClientPage },
      { path: 'clients/:clientId/edit', Component: ClientFormPage },
      { path: 'clients/:clientId/visits/new', Component: VisitFormPage },
      { path: 'clients/:clientId/visits/:visitId', Component: VisitFormPage },
      { path: 'clients/:clientId/style-ideas', Component: StyleIdeasPage },
    ],
  },
]
