import { useApiInfo } from '../api/info'

export function HomePage() {
  const { data, isPending, isError } = useApiInfo()

  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-semibold">Client hairstyle history</h1>
      <p className="text-stone-600">
        Track every client's styles and get AI-powered recommendations.
      </p>
      <p role="status" className="text-sm">
        {isPending && 'Checking backend…'}
        {isError && 'Backend unreachable'}
        {data && `Backend: ${data.status}`}
      </p>
    </section>
  )
}
