import { Link, useParams, useSearchParams } from 'react-router'
import { ApiError } from '../../api/client'
import { useClient, useClientVisits, type Client } from '../../api/clients'
import { buttonPrimary, buttonSecondary } from '../../components/ui'
import { formatDate, hairTypeLabel } from './format'
import { LatestVisit } from './LatestVisit'
import { VisitGallery } from './VisitGallery'
import { VisitTable } from './VisitTable'

export function ClientPage() {
  const { clientId = '' } = useParams()
  const client = useClient(clientId)

  if (client.isPending) {
    return (
      <p role="status" className="text-mauve">
        Loading client…
      </p>
    )
  }
  if (client.isError) {
    const notFound = client.error instanceof ApiError && client.error.status === 404
    return (
      <div role="alert" className="mx-auto flex max-w-6xl flex-col gap-3 pt-10">
        <h1 className="font-display text-4xl">
          {notFound ? 'Client not found' : "Couldn't load this client"}
        </h1>
        <p className="text-lg">
          {notFound
            ? "They may have been archived, or the link isn't for your salon. Search for them in the list."
            : 'Check your connection and refresh the page.'}
        </p>
        <Link to="/" className="font-bold text-cherry">
          Back to the start page
        </Link>
      </div>
    )
  }
  return <ClientProfile client={client.data} />
}

function ClientProfile({ client }: { client: Client }) {
  const visits = useClientVisits(client.id)
  const [searchParams, setSearchParams] = useSearchParams()
  const allVisits = visits.data?.pages.flatMap((page) => page.items) ?? []
  const [latest, ...earlier] = allVisits
  const view = client.photoConsent && searchParams.get('view') !== 'table' ? 'photos' : 'table'

  const about = [client.hairType && `${hairTypeLabel(client.hairType)}.`, client.hairNotes]
    .filter(Boolean)
    .join(' ')
  const contact = [client.phone, client.email].filter(Boolean).join(', ')

  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-12">
      <header className="flex flex-wrap items-end gap-x-10 gap-y-5">
        <h1 className="flex-[1_1_420px] font-display text-[clamp(3.25rem,8vw,7rem)] leading-[0.92] tracking-tight [overflow-wrap:anywhere]">
          {client.fullName}
        </h1>
        <div className="flex max-w-[30em] flex-[1_1_320px] flex-col gap-2">
          <p className="text-lg leading-relaxed">{about || 'No hair notes yet.'}</p>
          {contact && <p className="text-[15px] text-mauve">{contact}</p>}
          <p className="text-[15px] text-mauve">
            {client.photoConsent && client.photoConsentAt
              ? `Photo consent given ${formatDate(client.photoConsentAt)}.`
              : "No photo consent yet, so photos are hidden and aren't used for style ideas."}
          </p>
        </div>
        <div className="flex basis-full flex-wrap gap-3">
          <Link to={`/clients/${client.id}/visits/new`} className={buttonPrimary}>
            Add visit
          </Link>
          {client.photoConsent && (
            <Link to={`/clients/${client.id}/style-ideas`} className={buttonSecondary}>
              Style ideas
            </Link>
          )}
          <Link to={`/clients/${client.id}/edit`} className={buttonSecondary}>
            Edit details
          </Link>
        </div>
      </header>

      {visits.isPending && (
        <p role="status" className="text-mauve">
          Loading visits…
        </p>
      )}
      {visits.isError && (
        <p role="alert" className="text-cherry-dark">
          Couldn't load visits. Refresh the page to try again.
        </p>
      )}
      {visits.isSuccess && !latest && (
        <p className="rounded-2xl bg-paper px-6 py-5 text-lg">
          No visits recorded yet. Each visit's style, colour formula and photos will show here.
        </p>
      )}

      {latest && (
        <>
          <LatestVisit visit={latest} showPhotos={client.photoConsent} />

          <section aria-labelledby="visit-history" className="flex flex-col gap-5">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <h2 id="visit-history" className="font-display text-3xl">
                Visit history
              </h2>
              {client.photoConsent && (
                <div className="flex rounded-full border border-ink p-1">
                  {(['photos', 'table'] as const).map((option) => (
                    <button
                      key={option}
                      type="button"
                      aria-pressed={view === option}
                      onClick={() =>
                        setSearchParams(option === 'table' ? { view: 'table' } : {}, { replace: true })
                      }
                      className={`min-h-10 rounded-full px-5 font-bold ${
                        view === option ? 'bg-ink text-white' : 'text-ink hover:bg-blush-deep'
                      }`}
                    >
                      {option === 'photos' ? 'Photos' : 'Table'}
                    </button>
                  ))}
                </div>
              )}
            </div>

            {view === 'photos' ? <VisitGallery visits={earlier} /> : <VisitTable visits={allVisits} />}

            {visits.hasNextPage && (
              <button
                type="button"
                onClick={() => visits.fetchNextPage()}
                disabled={visits.isFetchingNextPage}
                className="min-h-12 self-start rounded-full border-2 border-ink px-6 font-bold hover:bg-blush-deep disabled:opacity-60"
              >
                {visits.isFetchingNextPage ? 'Loading…' : 'Show older visits'}
              </button>
            )}
          </section>
        </>
      )}
    </div>
  )
}
