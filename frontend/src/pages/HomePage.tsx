import { useApiInfo } from '../api/info'

export function HomePage() {
  const { data, isPending, isError } = useApiInfo()

  return (
    <section className="mx-auto flex max-w-6xl flex-col gap-5 pt-10">
      <h1 className="max-w-[12ch] font-display text-[clamp(3rem,7vw,6rem)] leading-[0.95]">
        Client hairstyle history
      </h1>
      <p className="max-w-[34em] text-lg leading-relaxed">
        Pick a client from the list to see their visits, colour formulas and photos.
      </p>
      <p role="status" className="text-sm text-mauve">
        {isPending && 'Checking backend…'}
        {isError && 'Backend unreachable'}
        {data && `Backend: ${data.status}`}
      </p>
    </section>
  )
}
