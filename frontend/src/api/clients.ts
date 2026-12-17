import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { apiGet } from './client'

/*
 * Client and visit API, as planned for milestone 3. The backend endpoints don't exist yet:
 * run `npm run dev:mock` to serve them from src/mocks. Field names follow the V4/V5 schema.
 */

export type HairType = 'STRAIGHT' | 'WAVY' | 'CURLY' | 'COILY'
export type Service =
  | 'CUT'
  | 'COLOUR'
  | 'HIGHLIGHTS'
  | 'PERM'
  | 'STRAIGHTENING'
  | 'TREATMENT'
  | 'STYLING'
  | 'EXTENSIONS'
export type PhotoKind = 'BEFORE' | 'AFTER' | 'REFERENCE' | 'AI_SOURCE'

/** One page of a keyset-paginated list; pass `nextCursor` back as `cursor` for the next page. */
export type Page<T> = { items: T[]; nextCursor: string | null }

export type ClientSummary = { id: string; fullName: string; lastVisitAt: string | null }

export type Client = {
  id: string
  fullName: string
  email: string | null
  phone: string | null
  hairType: HairType | null
  hairNotes: string | null
  photoConsent: boolean
  photoConsentAt: string | null
}

/** `url` is a short-lived presigned URL; photos are only returned for clients with photo consent. */
export type Photo = { id: string; kind: PhotoKind; url: string; takenAt: string }

export type Visit = {
  id: string
  visitedAt: string
  styleName: string
  services: Service[]
  colourFormula: string | null
  productsUsed: string | null
  notes: string | null
  stylistName: string | null
  photos: Photo[]
}

/** Active clients by name, optionally filtered by a search term. */
export function useClients(search: string) {
  return useInfiniteQuery({
    queryKey: ['clients', { search }],
    queryFn: ({ pageParam }) =>
      apiGet<Page<ClientSummary>>('/api/clients', { q: search, cursor: pageParam }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  })
}

export function useClient(clientId: string) {
  return useQuery({
    queryKey: ['clients', clientId],
    queryFn: () => apiGet<Client>(`/api/clients/${encodeURIComponent(clientId)}`),
  })
}

/** A client's visits, newest first. */
export function useClientVisits(clientId: string) {
  return useInfiniteQuery({
    queryKey: ['clients', clientId, 'visits'],
    queryFn: ({ pageParam }) =>
      apiGet<Page<Visit>>(`/api/clients/${encodeURIComponent(clientId)}/visits`, {
        cursor: pageParam,
      }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  })
}
