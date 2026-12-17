/** Thin fetch wrapper; later replaced by a client generated from the backend OpenAPI spec. */

export type FieldError = { field: string; message: string }

/**
 * A non-2xx response. `status` lets callers tell "not found" from "server down"; `detail` and
 * `fieldErrors` come from the backend's RFC 9457 problem details and are written for staff to read.
 */
export class ApiError extends Error {
  readonly status: number
  readonly detail: string | null
  readonly fieldErrors: FieldError[]

  constructor(status: number, path: string, detail: string | null = null, fieldErrors: FieldError[] = []) {
    super(detail ?? `${path} failed: ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.detail = detail
    this.fieldErrors = fieldErrors
  }
}

type TokenProvider = () => Promise<string | null>
let tokenProvider: TokenProvider = async () => null

/** Set by the auth layer: every API call sends the signed-in staff member's access token. */
export function setAccessTokenProvider(provider: TokenProvider) {
  tokenProvider = provider
}

async function headers(extra: Record<string, string> = {}) {
  const token = await tokenProvider()
  return { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...extra }
}

async function toError(res: Response, path: string) {
  let detail: string | null = null
  let fieldErrors: FieldError[] = []
  try {
    const body = (await res.json()) as { detail?: string; errors?: FieldError[] }
    detail = body.detail ?? null
    fieldErrors = body.errors ?? []
  } catch {
    // Not a problem-details body (e.g. a proxy error page).
  }
  return new ApiError(res.status, path, detail, fieldErrors)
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
  const res = await fetch(url, { headers: await headers() })
  if (!res.ok) {
    throw await toError(res, path)
  }
  return (await res.json()) as T
}

/** POST, PUT or DELETE. `body` is sent as JSON, or as-is when it is FormData (file uploads). */
export async function apiSend<T = void>(
  method: 'POST' | 'PUT' | 'DELETE',
  path: string,
  body?: unknown,
): Promise<T> {
  const isForm = body instanceof FormData
  const res = await fetch(path, {
    method,
    headers: await headers(body === undefined || isForm ? {} : { 'Content-Type': 'application/json' }),
    body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
  })
  if (!res.ok) {
    throw await toError(res, path)
  }
  return (res.status === 204 ? undefined : await res.json()) as T
}

/** The message to show staff for a failed request. */
export function errorMessage(error: unknown, fallback: string) {
  return error instanceof ApiError && error.detail ? error.detail : fallback
}
