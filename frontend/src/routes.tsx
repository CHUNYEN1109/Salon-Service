import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { HomePage } from './pages/HomePage'

export const routes: RouteObject[] = [
  {
    path: '/',
    Component: Layout,
    children: [{ index: true, Component: HomePage }],
  },
]
