import { Link } from 'react-router'
import type { Photo, Visit } from '../../api/clients'
import { formatDate, formatServices, photoKindLabel } from './format'

/** The most recent visit, shown large: before/after photos beside what was done. */
export function LatestVisit({ visit, showPhotos }: { visit: Visit; showPhotos: boolean }) {
  const photos = showPhotos
    ? (['BEFORE', 'AFTER'] as const)
        .map((kind) => visit.photos.find((p) => p.kind === kind))
        .filter((p): p is Photo => p !== undefined)
    : []
  const date = formatDate(visit.visitedAt)

  return (
    <section aria-labelledby="latest-visit" className="flex flex-wrap gap-6">
      {photos.length > 0 && (
        <div className="flex min-w-0 flex-[3_1_480px] items-start gap-3">
          {photos.map((p) => (
            <figure key={p.id} className="relative m-0 flex-1">
              <img
                src={p.url}
                alt={`${photoKindLabel(p.kind)} photo, ${date}`}
                className="block aspect-[3/4] w-full rounded-[20px] bg-blush-deep object-cover"
              />
              <figcaption className="absolute bottom-3 left-3 rounded-full bg-paper/90 px-3 py-1 text-sm">
                {photoKindLabel(p.kind)}
              </figcaption>
            </figure>
          ))}
        </div>
      )}

      <div className="flex flex-[2_1_320px] flex-col gap-4 py-2">
        <h2 id="latest-visit" className="font-display text-4xl leading-tight">
          {visit.styleName}
        </h2>
        <p className="text-mauve">
          Latest visit, {date}
          {visit.stylistName && `, with ${visit.stylistName}`}
        </p>
        <dl className="m-0 flex flex-col gap-3 border-t border-rose-line pt-4 text-[17px] leading-snug">
          {visit.services.length > 0 && <Detail label="Services" value={formatServices(visit.services)} />}
          {visit.colourFormula && <Detail label="Colour formula" value={visit.colourFormula} />}
          {visit.productsUsed && <Detail label="Products" value={visit.productsUsed} />}
        </dl>
        {visit.notes && (
          <p className="rounded-2xl bg-paper px-5 py-4 text-[17px] leading-relaxed whitespace-pre-line">
            {visit.notes}
          </p>
        )}
        <Link to={`/clients/${visit.clientId}/visits/${visit.id}`} className="self-start font-bold text-cherry">
          Edit this visit
        </Link>
      </div>
    </section>
  )
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="font-bold">{label}</dt>
      <dd className="m-0 whitespace-pre-line">{value}</dd>
    </div>
  )
}
