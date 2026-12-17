import { useDeferredValue, useState } from 'react'
import { Link, NavLink } from 'react-router'
import { useClients } from '../../api/clients'
import { formatDate } from './format'

/** The front-desk client list: search, then pick a client to open their history. */
export function ClientSidebar() {
  const [search, setSearch] = useState('')
  const deferredSearch = useDeferredValue(search.trim())
  const clients = useClients(deferredSearch)
  const items = clients.data?.pages.flatMap((page) => page.items) ?? []

  return (
    <nav
      aria-label="Clients"
      className="flex shrink-0 flex-col gap-4 border-b border-rose-line bg-paper px-4 py-5 md:sticky md:top-0 md:h-screen md:w-76 md:border-r md:border-b-0"
    >
      <Link to="/" className="px-2 font-display text-2xl no-underline">
        Salon Service
      </Link>

      <label className="flex flex-col gap-1.5 px-2 text-sm text-mauve">
        Search clients
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Name"
          className="h-11 rounded-xl border border-rose-line bg-white px-3 text-base text-ink placeholder:text-mauve/70"
        />
      </label>

      <div className="-mx-1 max-h-72 overflow-y-auto px-1 md:max-h-none md:flex-1">
        {clients.isPending && (
          <p role="status" className="px-3 py-2 text-mauve">
            Loading clients…
          </p>
        )}
        {clients.isError && (
          <p role="alert" className="px-3 py-2 text-cherry-dark">
            Couldn't load clients. Check your connection and refresh the page.
          </p>
        )}
        {clients.isSuccess && items.length === 0 && (
          <p className="px-3 py-2 text-mauve">
            {deferredSearch ? `No clients match "${deferredSearch}".` : 'No clients yet.'}
          </p>
        )}
        <ul className="flex flex-col gap-0.5">
          {items.map((client) => (
            <li key={client.id}>
              <NavLink
                to={`/clients/${client.id}`}
                className={({ isActive }) =>
                  `flex min-h-12 items-center justify-between gap-3 rounded-xl px-3 no-underline ${
                    isActive ? 'bg-cherry font-bold text-white' : 'text-ink hover:bg-blush'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    <span className="truncate">{client.fullName}</span>
                    <span
                      className={`shrink-0 text-[13px] font-normal ${isActive ? 'text-white' : 'text-mauve'}`}
                    >
                      {client.lastVisitAt ? formatDate(client.lastVisitAt, 'short') : 'No visits'}
                    </span>
                  </>
                )}
              </NavLink>
            </li>
          ))}
        </ul>
        {clients.hasNextPage && (
          <button
            type="button"
            onClick={() => clients.fetchNextPage()}
            disabled={clients.isFetchingNextPage}
            className="mt-2 min-h-11 w-full rounded-xl border border-rose-line font-bold text-ink hover:bg-blush disabled:opacity-60"
          >
            {clients.isFetchingNextPage ? 'Loading…' : 'Show more clients'}
          </button>
        )}
      </div>
    </nav>
  )
}
