import { Link } from 'react-router'
import type { Visit } from '../../api/clients'
import { formatDate, formatServices } from './format'

const cell = 'border-b border-rose-line/60 px-4 py-3.5 text-left align-top'

/** Every visit as one row: the front-desk view for scanning formulas and notes. */
export function VisitTable({ visits }: { visits: Visit[] }) {
  return (
    <div className="overflow-x-auto rounded-2xl border border-rose-line bg-paper">
      <table className="w-full min-w-[820px] border-separate border-spacing-0 text-[15px] tabular-nums">
        <thead>
          <tr className="text-sm text-mauve">
            <th scope="col" className={`${cell} w-[14%] font-bold`}>Date</th>
            <th scope="col" className={`${cell} w-[20%] font-bold`}>Style</th>
            <th scope="col" className={`${cell} w-[30%] font-bold`}>Colour formula</th>
            <th scope="col" className={`${cell} w-[26%] font-bold`}>Notes</th>
            <th scope="col" className={`${cell} w-[10%] font-bold`}>Stylist</th>
            <th scope="col" className={cell}><span className="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody className="[&>tr:last-child>*]:border-b-0">
          {visits.map((visit) => (
            <tr key={visit.id}>
              <th scope="row" className={`${cell} font-bold`}>
                {formatDate(visit.visitedAt, 'short')}
              </th>
              <td className={cell}>
                {visit.styleName}
                {visit.services.length > 0 && (
                  <span className="block text-sm text-mauve">{formatServices(visit.services)}</span>
                )}
              </td>
              <td className={`${cell} whitespace-pre-line`}>{visit.colourFormula ?? 'None'}</td>
              <td className={`${cell} whitespace-pre-line`}>{visit.notes ?? ''}</td>
              <td className={cell}>{visit.stylistName ?? 'Not recorded'}</td>
              <td className={cell}>
                <Link
                  to={`/clients/${visit.clientId}/visits/${visit.id}`}
                  aria-label={`Edit visit of ${formatDate(visit.visitedAt)}`}
                  className="font-bold text-cherry"
                >
                  Edit
                </Link>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
