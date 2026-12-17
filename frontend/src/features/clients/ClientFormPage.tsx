import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, errorMessage } from '../../api/client'
import {
  HAIR_TYPES,
  useClient,
  useCreateClient,
  useDeleteClient,
  useUpdateClient,
  type Client,
  type ClientInput,
  type HairType,
} from '../../api/clients'
import { buttonDanger, buttonPrimary, buttonQuiet, buttonSecondary, Field, inputClass } from '../../components/ui'
import { fieldError, orNull } from '../../components/forms'
import { hairTypeLabel } from './format'

/** `/clients/new` and `/clients/:clientId/edit`. */
export function ClientFormPage() {
  const { clientId } = useParams()
  if (!clientId) return <ClientForm client={null} />
  return <EditClient clientId={clientId} />
}

function EditClient({ clientId }: { clientId: string }) {
  const client = useClient(clientId)
  if (client.isPending) {
    return (
      <p role="status" className="text-mauve">
        Loading client…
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
  return <ClientForm key={client.data.id} client={client.data} />
}

function ClientForm({ client }: { client: Client | null }) {
  const navigate = useNavigate()
  const create = useCreateClient()
  const update = useUpdateClient(client?.id ?? '')
  const save = client ? update : create
  const [form, setForm] = useState({
    fullName: client?.fullName ?? '',
    email: client?.email ?? '',
    phone: client?.phone ?? '',
    hairType: (client?.hairType ?? '') as HairType | '',
    hairNotes: client?.hairNotes ?? '',
    photoConsent: client?.photoConsent ?? false,
  })
  const withdrawingConsent = Boolean(client?.photoConsent) && !form.photoConsent
  const errors = save.error instanceof ApiError ? save.error.fieldErrors : []

  function set<K extends keyof typeof form>(key: K, value: (typeof form)[K]) {
    setForm((f) => ({ ...f, [key]: value }))
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    const input: ClientInput = {
      fullName: form.fullName.trim(),
      email: orNull(form.email),
      phone: orNull(form.phone),
      hairType: form.hairType || null,
      hairNotes: orNull(form.hairNotes),
      photoConsent: form.photoConsent,
    }
    save.mutate(input, { onSuccess: (saved) => navigate(`/clients/${saved.id}`) })
  }

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-8">
      <h1 className="font-display text-5xl leading-tight">{client ? `Edit ${client.fullName}` : 'New client'}</h1>

      <form onSubmit={submit} className="flex flex-col gap-6" noValidate>
        <Field label="Full name" error={fieldError(errors, 'fullName')}>
          <input
            value={form.fullName}
            onChange={(e) => set('fullName', e.target.value)}
            required
            maxLength={200}
            autoComplete="off"
            className={inputClass}
          />
        </Field>
        <div className="grid gap-6 sm:grid-cols-2">
          <Field label="Phone (optional)" error={fieldError(errors, 'phone')}>
            <input
              type="tel"
              value={form.phone}
              onChange={(e) => set('phone', e.target.value)}
              maxLength={40}
              autoComplete="off"
              className={inputClass}
            />
          </Field>
          <Field label="Email (optional)" error={fieldError(errors, 'email')}>
            <input
              type="email"
              value={form.email}
              onChange={(e) => set('email', e.target.value)}
              maxLength={320}
              autoComplete="off"
              className={inputClass}
            />
          </Field>
        </div>
        <Field label="Hair type (optional)">
          <select
            value={form.hairType}
            onChange={(e) => set('hairType', e.target.value as typeof form.hairType)}
            className={inputClass}
          >
            <option value="">Not recorded</option>
            {HAIR_TYPES.map((t) => (
              <option key={t} value={t}>
                {hairTypeLabel(t)}
              </option>
            ))}
          </select>
        </Field>
        <Field
          label="Hair notes (optional)"
          hint="Texture, natural level, allergies, how they wear it day to day."
          error={fieldError(errors, 'hairNotes')}
        >
          <textarea
            value={form.hairNotes}
            onChange={(e) => set('hairNotes', e.target.value)}
            rows={4}
            maxLength={4000}
            className={`${inputClass} py-2.5`}
          />
        </Field>

        <fieldset className="flex flex-col gap-3 rounded-2xl bg-paper px-5 py-4">
          <legend className="sr-only">Photo consent</legend>
          <label className="flex items-start gap-3 text-[17px]">
            <input
              type="checkbox"
              checked={form.photoConsent}
              onChange={(e) => set('photoConsent', e.target.checked)}
              className="mt-1 size-5 accent-cherry"
            />
            <span>
              <span className="font-bold">The client agrees to photos.</span> Their before and after photos are kept
              with their history and can be used for AI style ideas.
            </span>
          </label>
          {withdrawingConsent && (
            <p role="alert" className="rounded-xl bg-blush-deep px-4 py-3 text-cherry-dark">
              Saving will permanently delete all of this client's photos and style ideas.
            </p>
          )}
        </fieldset>

        {save.isError && errors.length === 0 && (
          <p role="alert" className="text-cherry-dark">
            {errorMessage(save.error, "Couldn't save the client. Try again.")}
          </p>
        )}
        <div className="flex flex-wrap gap-3">
          <button type="submit" disabled={save.isPending} className={buttonPrimary}>
            {save.isPending ? 'Saving…' : client ? 'Save changes' : 'Add client'}
          </button>
          <Link to={client ? `/clients/${client.id}` : '/'} className={buttonQuiet}>
            Cancel
          </Link>
        </div>
      </form>

      {client && <DeleteClient client={client} />}
    </div>
  )
}

function DeleteClient({ client }: { client: Client }) {
  const navigate = useNavigate()
  const remove = useDeleteClient(client.id)
  const [confirming, setConfirming] = useState(false)

  return (
    <section aria-labelledby="delete-client" className="flex flex-col gap-3 border-t border-rose-line pt-8">
      <h2 id="delete-client" className="text-xl font-bold">
        Delete this client
      </h2>
      <p>For erasure requests. Deletes their details, every visit, photo and style idea. This can't be undone.</p>
      {!confirming ? (
        <button type="button" onClick={() => setConfirming(true)} className={`${buttonSecondary} self-start`}>
          Delete client
        </button>
      ) : (
        <div className="flex flex-col gap-3 rounded-2xl bg-blush-deep px-5 py-4">
          <p className="font-bold">Delete {client.fullName} and all of their history?</p>
          {remove.isError && (
            <p role="alert" className="text-cherry-dark">
              {errorMessage(remove.error, "Couldn't delete the client. Try again.")}
            </p>
          )}
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              disabled={remove.isPending}
              onClick={() => remove.mutate(undefined, { onSuccess: () => navigate('/') })}
              className={buttonDanger}
            >
              {remove.isPending ? 'Deleting…' : `Delete ${client.fullName}`}
            </button>
            <button type="button" onClick={() => setConfirming(false)} className={buttonQuiet}>
              Keep client
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
