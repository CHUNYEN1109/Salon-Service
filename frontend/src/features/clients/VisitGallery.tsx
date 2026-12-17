import { Link } from 'react-router'
import type { Visit } from '../../api/clients'
import { formatDate } from './format'

/** Earlier visits as a lookbook: the after photo of each, with what was done. */
export function VisitGallery({ visits }: { visits: Visit[] }) {
  if (visits.length === 0) {
    return <p className="text-mauve">This was the first visit. Earlier visits will show here.</p>
  }

  return (
    <ul className="m-0 grid list-none grid-cols-[repeat(auto-fill,minmax(150px,1fr))] gap-4 sm:grid-cols-[repeat(auto-fill,minmax(220px,1fr))] sm:gap-5 p-0">
      {visits.map((visit) => {
        const date = formatDate(visit.visitedAt)
        const photo = visit.photos.find((p) => p.kind === 'AFTER') ?? visit.photos[0]
        return (
          <li key={visit.id} className="flex flex-col gap-2">
            {photo ? (
              <img
                src={photo.url}
                alt={`${visit.styleName}, ${date}`}
                className="aspect-[4/5] w-full rounded-2xl bg-blush-deep object-cover"
              />
            ) : (
              <div className="flex aspect-[4/5] w-full items-end rounded-2xl bg-blush-deep p-4 text-sm text-mauve">
                No photo from this visit
              </div>
            )}
            <h3 className="mt-1 text-[17px] font-bold">
              <Link to={`/clients/${visit.clientId}/visits/${visit.id}`} className="text-ink no-underline hover:underline">
                {visit.styleName}
              </Link>
            </h3>
            <p className="text-[15px] leading-snug text-mauve">
              {date}
              {visit.stylistName && `, ${visit.stylistName}`}
              {visit.colourFormula && (
                <>
                  <br />
                  {visit.colourFormula.split('\n')[0]}
                </>
              )}
            </p>
          </li>
        )
      })}
    </ul>
  )
}
