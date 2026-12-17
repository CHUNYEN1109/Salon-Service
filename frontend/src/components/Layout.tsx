import { Outlet } from 'react-router'
import { ClientSidebar } from '../features/clients/ClientSidebar'

export function Layout() {
  return (
    <div className="flex min-h-screen flex-col bg-blush font-sans text-ink md:flex-row">
      <ClientSidebar />
      <main className="min-w-0 flex-1 px-4 pt-7 pb-16 sm:px-8 lg:px-14">
        <Outlet />
      </main>
    </div>
  )
}
