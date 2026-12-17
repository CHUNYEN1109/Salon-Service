/** Thin fetch wrapper; later replaced by a client generated from the backend OpenAPI spec. */

/** A non-2xx response; `status` lets callers tell "not found" from "server down". */
export class ApiError extends Error {
  readonly status: number

  constructor(status: number, path: string) {
    super(`GET ${path} failed: ${status}`)
    this.name = 'ApiError'
    this.status = status
  }
}

/** GET `path` as JSON. Query params that are undefined or empty are left out. */
export async function apiGet<T>(
  path: string,
  params: Record<string, string | undefined> = {},
): Promise<T> {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value) query.set(key, value)
  }
  const url = query.size > 0 ? `${path}?${query}` : path
  const res = await fetch(url, { headers: { Accept: 'application/json' } })
  if (!res.ok) {
    throw new ApiError(res.status, path)
  }
  return (await res.json()) as T
}
