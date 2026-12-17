import { useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { errorMessage } from '../../api/client'
import { useClient, useClientPhotos, useUploadPhoto, type Client } from '../../api/clients'
import { useRequestStyleIdeas, useStyleIdeas, type StyleIdeas } from '../../api/styleIdeas'
import { buttonPrimary, buttonSecondary, Field, inputClass } from '../../components/ui'
import { formatDate, photoKindLabel } from '../clients/format'
import { StyleIdeasResult } from './StyleIdeasResult'

/** `/clients/:clientId/style-ideas`: ask Claude for styles that suit the client, from one of their photos. */
export function StyleIdeasPage() {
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
    return (
      <p role="alert" className="text-lg">
        Couldn't load this client. <Link to="/">Back to the start page</Link>
      </p>
    )
  }
  return <StyleIdeasFor client={client.data} />
}

function StyleIdeasFor({ client }: { client: Client }) {
  return (
    <div className="mx-auto flex max-w-6xl flex-col gap-10">
      <div className="flex flex-col gap-2">
        <Link to={`/clients/${client.id}`} className="self-start font-bold text-cherry">
          {client.fullName}
        </Link>
        <h1 className="font-display text-[clamp(2.75rem,6vw,4.5rem)] leading-[0.95]">Style ideas</h1>
      </div>
      {client.photoConsent ? (
        <>
          <RequestForm client={client} />
          <History clientId={client.id} />
        </>
      ) : (
        <p className="max-w-[34em] rounded-2xl bg-paper px-6 py-5 text-lg">
          Style ideas work from a photo, and {client.fullName} hasn't agreed to photos.{' '}
          <Link to={`/clients/${client.id}/edit`} className="font-bold text-cherry">
            Record their consent
          </Link>{' '}
          if they agree.
        </p>
      )}
    </div>
  )
}

function RequestForm({ client }: { client: Client }) {
  const photos = useClientPhotos(client.id)
  const upload = useUploadPhoto(client.id)
  const request = useRequestStyleIdeas(client.id)
  const [chosen, setChosen] = useState<string | null>(null)
  const [brief, setBrief] = useState('')
  const fileInput = useRef<HTMLInputElement>(null)
  const usable = (photos.data ?? []).filter((p) => p.contentType !== 'image/heic')
  const photoId = chosen ?? usable[0]?.id ?? null

  function onFile(file: File | undefined) {
    if (!file) return
    upload.mutate(
      { file, kind: 'AI_SOURCE', visitId: null },
      {
        onSuccess: (photo) => setChosen(photo.id),
        onSettled: () => {
          if (fileInput.current) fileInput.current.value = ''
        },
      },
    )
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (photoId) request.mutate({ photoId, brief: brief.trim() }, { onSuccess: () => setBrief('') })
  }

  return (
    <form onSubmit={submit} className="grid gap-8 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
      <fieldset className="flex min-w-0 flex-col gap-3">
        <legend className="mb-1 font-bold">Photo to work from</legend>
        {photos.isPending && (
          <p role="status" className="text-mauve">
            Loading photos…
          </p>
        )}
        {photos.isSuccess && usable.length === 0 && (
          <p className="text-mauve">No photos yet. Take one of the client with their hair down and face visible.</p>
        )}
        <div className="flex gap-3 overflow-x-auto pb-2">
          {usable.map((photo) => (
            <label key={photo.id} className="group relative w-32 shrink-0 cursor-pointer">
              <input
                type="radio"
                name="photo"
                checked={photo.id === photoId}
                onChange={() => setChosen(photo.id)}
                className="peer sr-only"
              />
              <img
                src={photo.url}
                alt={`${photoKindLabel(photo.kind)} photo, ${formatDate(photo.takenAt, 'short')}`}
                className="block aspect-[3/4] w-full rounded-2xl bg-blush-deep object-cover outline-4 outline-offset-2 outline-transparent peer-checked:outline-cherry peer-focus-visible:outline-ink"
              />
              <span className="mt-1.5 block text-sm text-mauve">
                {photoKindLabel(photo.kind)}, {formatDate(photo.takenAt, 'short')}
              </span>
            </label>
          ))}
        </div>
        <label className={`${buttonSecondary} cursor-pointer self-start has-disabled:opacity-60`}>
          {upload.isPending ? 'Uploading…' : 'Upload a new photo'}
          <input
            ref={fileInput}
            type="file"
            accept="image/jpeg,image/png,image/webp"
            disabled={upload.isPending}
            onChange={(e) => onFile(e.target.files?.[0])}
            className="sr-only"
          />
        </label>
        {upload.isError && (
          <p role="alert" className="text-cherry-dark">
            {errorMessage(upload.error, "Couldn't upload the photo. Try again.")}
          </p>
        )}
      </fieldset>

      <div className="flex flex-col gap-5">
        <Field
          label="What is the client after? (optional)"
          hint="Length, colour, upkeep, an occasion. Don't include names or contact details: this is sent to Claude, an AI service."
        >
          <textarea
            value={brief}
            onChange={(e) => setBrief(e.target.value)}
            rows={4}
            maxLength={1000}
            placeholder="Something lower maintenance that still looks bright in summer"
            className={`${inputClass} py-2.5`}
          />
        </Field>
        <p className="text-[15px] leading-snug text-mauve">
          Claude sees the photo, hair type, and the style, services and colour formula of the last five visits. It
          never sees the client's name, contact details or visit notes.
        </p>
        {request.isError && (
          <p role="alert" className="text-cherry-dark">
            {errorMessage(request.error, "Couldn't ask for style ideas. Try again.")}
          </p>
        )}
        <button type="submit" disabled={!photoId || request.isPending} className={`${buttonPrimary} self-start`}>
          {request.isPending ? 'Sending…' : 'Get style ideas'}
        </button>
      </div>
    </form>
  )
}

function History({ clientId }: { clientId: string }) {
  const ideas = useStyleIdeas(clientId)

  if (ideas.isPending) {
    return (
      <p role="status" className="text-mauve">
        Loading style ideas…
      </p>
    )
  }
  if (ideas.isError) {
    return (
      <p role="alert" className="text-cherry-dark">
        Couldn't load earlier style ideas. Refresh the page to try again.
      </p>
    )
  }
  if (ideas.data.length === 0) {
    return <p className="text-lg text-mauve">No style ideas yet. Pick a photo and ask for some.</p>
  }
  const [latest, ...earlier] = ideas.data
  return (
    <div className="flex flex-col gap-12">
      <StyleIdeasResult clientId={clientId} ideas={latest} />
      {earlier.length > 0 && (
        <section aria-labelledby="earlier-ideas" className="flex flex-col gap-4">
          <h2 id="earlier-ideas" className="font-display text-3xl">
            Earlier ideas
          </h2>
          {earlier.map((item) => (
            <Earlier key={item.id} clientId={clientId} ideas={item} />
          ))}
        </section>
      )}
    </div>
  )
}

function Earlier({ clientId, ideas }: { clientId: string; ideas: StyleIdeas }) {
  const chosen = ideas.styles.find((s) => s.chosen)
  return (
    <details className="rounded-2xl bg-paper px-5 py-4">
      <summary className="cursor-pointer text-[17px]">
        <span className="font-bold">{formatDate(ideas.createdAt)}</span>
        {chosen ? `, client chose ${chosen.name}` : ideas.status === 'FAILED' ? ', didn’t finish' : ''}
      </summary>
      <div className="pt-5">
        <StyleIdeasResult clientId={clientId} ideas={ideas} compact />
      </div>
    </details>
  )
}
