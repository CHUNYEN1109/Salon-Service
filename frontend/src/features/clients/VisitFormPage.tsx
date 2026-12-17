import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ApiError, errorMessage } from '../../api/client'
import {
  SERVICES,
  useClient,
  useClientVisits,
  useDeletePhoto,
  useDeleteVisit,
  useSaveVisit,
  useUploadPhoto,
  type Client,
  type PhotoKind,
  type Service,
  type Visit,
  type VisitInput,
} from '../../api/clients'
import { useStaff } from '../../api/me'
import {
  buttonDanger,
  buttonPrimary,
  buttonQuiet,
  buttonSecondary,
  Field,
  inputClass
} from '../../components/ui'
import { fieldError, orNull } from '../../components/forms'
import { formatServices, photoKindLabel } from './format'

/** `/clients/:clientId/visits/new` and `/clients/:clientId/visits/:visitId`. */
export function VisitFormPage() {
  const { clientId = '', visitId } = useParams()
  const client = useClient(clientId)
  const visits = useClientVisits(clientId)

  if (client.isPending || (visitId && visits.isPending)) {
    return (
      <p role="status" className="text-mauve">
        Loading…
      </p>
    )
  }
  if (client.isError) {
    return (
      <p role="alert" className="text-lg">
        Couldn't load this client. <Link to="/">Back to the start page</Link>
      </p>
    )
  }
  if (!visitId) return <VisitForm client={client.data} visit={null} />

  const visit = visits.data?.pages.flatMap((p) => p.items).find((v) => v.id === visitId)
  if (!visit) {
    return (
      <p role="alert" className="text-lg">
        This visit isn't in the loaded history. <Link to={`/clients/${clientId}`}>Back to {client.data.fullName}</Link>
      </p>
    )
  }
  return <VisitForm key={visit.id} client={client.data} visit={visit} />
}

/** `yyyy-mm-dd` in local time, for a date input. */
function toDateInput(iso: string) {
  const d = new Date(iso)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** Keeps the original time of day when the date changes; new visits default to midday. */
function fromDateInput(date: string, original: string | null) {
  const [y, m, d] = date.split('-').map(Number)
  const base = original ? new Date(original) : new Date(y, m - 1, d, 12)
  base.setFullYear(y, m - 1, d)
  return base.toISOString()
}

function VisitForm({ client, visit }: { client: Client; visit: Visit | null }) {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const staff = useStaff()
  const save = useSaveVisit(client.id)
  const [form, setForm] = useState(() => ({
    date: toDateInput(visit?.visitedAt ?? new Date().toISOString()),
    styleName: visit?.styleName ?? '',
    stylistId: visit?.stylistId ?? '',
    services: visit?.services ?? ([] as Service[]),
    colourFormula: visit?.colourFormula ?? '',
    productsUsed: visit?.productsUsed ?? '',
    notes: visit?.notes ?? '',
    clientRating: visit?.clientRating ? String(visit.clientRating) : '',
  }))
  const errors = save.error instanceof ApiError ? save.error.fieldErrors : []
  const backToClient = `/clients/${client.id}`
  const stylistKnown = !visit?.stylistId || staff.data?.some((s) => s.id === visit.stylistId)

  function set<K extends keyof typeof form>(key: K, value: (typeof form)[K]) {
    setForm((f) => ({ ...f, [key]: value }))
  }

  function toggleService(service: Service) {
    set('services', form.services.includes(service) ? form.services.filter((s) => s !== service) : [...form.services, service])
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    const input: VisitInput = {
      visitedAt: fromDateInput(form.date, visit?.visitedAt ?? null),
      styleName: form.styleName.trim(),
      stylistId: form.stylistId || null,
      services: SERVICES.filter((s) => form.services.includes(s)),
      colourFormula: orNull(form.colourFormula),
      productsUsed: orNull(form.productsUsed),
      notes: orNull(form.notes),
      clientRating: form.clientRating ? Number(form.clientRating) : null,
    }
    save.mutate(
      { visitId: visit?.id ?? null, input },
      {
        onSuccess: (saved) =>
          // A new visit for a client with photo consent goes on to its photos.
          navigate(!visit && client.photoConsent ? `${backToClient}/visits/${saved.id}?added=1` : backToClient),
      },
    )
  }

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-8">
      <div className="flex flex-col gap-2">
        <Link to={backToClient} className="self-start font-bold text-cherry">
          {client.fullName}
        </Link>
        <h1 className="font-display text-5xl leading-tight">{visit ? 'Edit visit' : 'New visit'}</h1>
      </div>
      {searchParams.get('added') && (
        <p role="status" className="rounded-2xl bg-paper px-5 py-4 text-lg">
          Visit added. Add before and after photos below, or go back to {client.fullName}.
        </p>
      )}

      <form onSubmit={submit} className="flex flex-col gap-6" noValidate>
        <div className="grid gap-6 sm:grid-cols-2">
          <Field label="Date" error={fieldError(errors, 'visitedAt')}>
            <input
              type="date"
              value={form.date}
              onChange={(e) => set('date', e.target.value)}
              required
              className={inputClass}
            />
          </Field>
          <Field label="Stylist" error={fieldError(errors, 'stylistId')}>
            <select value={form.stylistId} onChange={(e) => set('stylistId', e.target.value)} className={inputClass}>
              <option value="">Not recorded</option>
              {!stylistKnown && visit?.stylistId && (
                <option value={visit.stylistId}>{visit.stylistName ?? 'Former staff'}</option>
              )}
              {staff.data?.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.displayName}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <Field label="Style" hint="What the client walked out with, e.g. Balayage refresh and trim." error={fieldError(errors, 'styleName')}>
          <input
            value={form.styleName}
            onChange={(e) => set('styleName', e.target.value)}
            required
            maxLength={200}
            className={inputClass}
          />
        </Field>
        <fieldset className="flex flex-col gap-2">
          <legend className="mb-1.5 font-bold">Services</legend>
          <div className="flex flex-wrap gap-2">
            {SERVICES.map((service) => (
              <label
                key={service}
                className="flex min-h-11 cursor-pointer items-center gap-2 rounded-full border border-rose-line bg-white px-4 has-checked:border-cherry has-checked:bg-cherry has-checked:text-white"
              >
                <input
                  type="checkbox"
                  checked={form.services.includes(service)}
                  onChange={() => toggleService(service)}
                  className="sr-only"
                />
                {formatServices([service])}
              </label>
            ))}
          </div>
        </fieldset>
        <Field label="Colour formula (optional)" hint="One step per line." error={fieldError(errors, 'colourFormula')}>
          <textarea
            value={form.colourFormula}
            onChange={(e) => set('colourFormula', e.target.value)}
            rows={3}
            maxLength={2000}
            className={`${inputClass} py-2.5 font-normal`}
          />
        </Field>
        <Field label="Products (optional)" error={fieldError(errors, 'productsUsed')}>
          <input
            value={form.productsUsed}
            onChange={(e) => set('productsUsed', e.target.value)}
            maxLength={2000}
            className={inputClass}
          />
        </Field>
        <Field label="Notes (optional)" hint="For the salon team only. Notes are never sent to AI." error={fieldError(errors, 'notes')}>
          <textarea
            value={form.notes}
            onChange={(e) => set('notes', e.target.value)}
            rows={4}
            maxLength={4000}
            className={`${inputClass} py-2.5`}
          />
        </Field>
        <Field label="How happy was the client? (optional)" error={fieldError(errors, 'clientRating')}>
          <select value={form.clientRating} onChange={(e) => set('clientRating', e.target.value)} className={`${inputClass} sm:w-60`}>
            <option value="">Not recorded</option>
            {[5, 4, 3, 2, 1].map((n) => (
              <option key={n} value={n}>
                {n} out of 5
              </option>
            ))}
          </select>
        </Field>

        {save.isError && errors.length === 0 && (
          <p role="alert" className="text-cherry-dark">
            {errorMessage(save.error, "Couldn't save the visit. Try again.")}
          </p>
        )}
        <div className="flex flex-wrap gap-3">
          <button type="submit" disabled={save.isPending} className={buttonPrimary}>
            {save.isPending ? 'Saving…' : visit ? 'Save visit' : 'Add visit'}
          </button>
          <Link to={backToClient} className={buttonQuiet}>
            {visit ? 'Back' : 'Cancel'}
          </Link>
        </div>
      </form>

      {visit && client.photoConsent && <VisitPhotos client={client} visit={visit} />}
      {visit && !client.photoConsent && (
        <p className="text-mauve">Photos can be added once the client agrees to photos.</p>
      )}
      {visit && <DeleteVisit clientId={client.id} visit={visit} />}
    </div>
  )
}

function VisitPhotos({ client, visit }: { client: Client; visit: Visit }) {
  const upload = useUploadPhoto(client.id)
  const remove = useDeletePhoto()
  const [kind, setKind] = useState<PhotoKind>(visit.photos.some((p) => p.kind === 'BEFORE') ? 'AFTER' : 'BEFORE')
  const fileInput = useRef<HTMLInputElement>(null)

  function onFile(file: File | undefined) {
    if (!file) return
    upload.mutate(
      { file, kind, visitId: visit.id },
      {
        onSettled: () => {
          if (fileInput.current) fileInput.current.value = ''
        },
      },
    )
  }

  return (
    <section aria-labelledby="visit-photos" className="flex flex-col gap-4 border-t border-rose-line pt-8">
      <h2 id="visit-photos" className="font-display text-3xl">
        Photos
      </h2>
      {visit.photos.length === 0 && <p className="text-mauve">No photos from this visit yet.</p>}
      <ul className="m-0 grid list-none grid-cols-[repeat(auto-fill,minmax(140px,1fr))] gap-4 p-0">
        {visit.photos.map((photo) => (
          <li key={photo.id} className="flex flex-col gap-2">
            <img
              src={photo.url}
              alt={`${photoKindLabel(photo.kind)} photo`}
              className="block aspect-[3/4] w-full rounded-2xl bg-blush-deep object-cover"
            />
            <div className="flex items-center justify-between gap-2">
              <span>{photoKindLabel(photo.kind)}</span>
              <button
                type="button"
                onClick={() => remove.mutate(photo.id)}
                disabled={remove.isPending}
                aria-label={`Delete ${photoKindLabel(photo.kind).toLowerCase()} photo`}
                className={buttonQuiet}
              >
                Delete
              </button>
            </div>
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap items-end gap-3">
        <Field label="Photo type">
          <select value={kind} onChange={(e) => setKind(e.target.value as PhotoKind)} className={`${inputClass} w-44`}>
            {(['BEFORE', 'AFTER', 'REFERENCE'] as const).map((k) => (
              <option key={k} value={k}>
                {photoKindLabel(k)}
              </option>
            ))}
          </select>
        </Field>
        <label className={`${buttonSecondary} cursor-pointer has-disabled:opacity-60`}>
          {upload.isPending ? 'Uploading…' : 'Upload photo'}
          <input
            ref={fileInput}
            type="file"
            accept="image/jpeg,image/png,image/webp,image/heic"
            disabled={upload.isPending}
            onChange={(e) => onFile(e.target.files?.[0])}
            className="sr-only"
          />
        </label>
      </div>
      <p className="text-[15px] text-mauve">JPEG, PNG, WebP or HEIC, up to 20 MB.</p>
      {(upload.isError || remove.isError) && (
        <p role="alert" className="text-cherry-dark">
          {errorMessage(upload.error ?? remove.error, "Couldn't update photos. Try again.")}
        </p>
      )}
    </section>
  )
}

function DeleteVisit({ clientId, visit }: { clientId: string; visit: Visit }) {
  const navigate = useNavigate()
  const remove = useDeleteVisit()
  const [confirming, setConfirming] = useState(false)

  return (
    <section aria-label="Delete visit" className="flex flex-col gap-3 border-t border-rose-line pt-8">
      {!confirming ? (
        <button type="button" onClick={() => setConfirming(true)} className={`${buttonSecondary} self-start`}>
          Delete visit
        </button>
      ) : (
        <div className="flex flex-col gap-3 rounded-2xl bg-blush-deep px-5 py-4">
          <p className="font-bold">Delete this visit? Its photos stay in the client's photo library. This can't be undone.</p>
          {remove.isError && (
            <p role="alert" className="text-cherry-dark">
              {errorMessage(remove.error, "Couldn't delete the visit. Try again.")}
            </p>
          )}
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              disabled={remove.isPending}
              onClick={() => remove.mutate(visit.id, { onSuccess: () => navigate(`/clients/${clientId}`) })}
              className={buttonDanger}
            >
              {remove.isPending ? 'Deleting…' : 'Delete visit'}
            </button>
            <button type="button" onClick={() => setConfirming(false)} className={buttonQuiet}>
              Keep visit
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
