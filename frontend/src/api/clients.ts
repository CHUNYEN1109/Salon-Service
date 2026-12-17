import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiGet, apiSend } from './client'

/* Client, visit and photo API (backend packages client, visit, media). */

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

export const HAIR_TYPES: HairType[] = ['STRAIGHT', 'WAVY', 'CURLY', 'COILY']
export const SERVICES: Service[] = [
  'CUT',
  'COLOUR',
  'HIGHLIGHTS',
  'PERM',
  'STRAIGHTENING',
  'TREATMENT',
  'STYLING',
  'EXTENSIONS',
]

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

export type ClientInput = {
  fullName: string
  email: string | null
  phone: string | null
  hairType: HairType | null
  hairNotes: string | null
  photoConsent: boolean
}

/** `url` is a short-lived presigned URL; photos are only returned for clients with photo consent. */
export type Photo = {
  id: string
  visitId: string | null
  kind: PhotoKind
  contentType: string
  url: string
  takenAt: string
}

export type Visit = {
  id: string
  clientId: string
  visitedAt: string
  styleName: string
  services: Service[]
  colourFormula: string | null
  productsUsed: string | null
  notes: string | null
  clientRating: number | null
  stylistId: string | null
  /** Null when the stylist has left the salon or none was recorded. */
  stylistName: string | null
  photos: Photo[]
}

export type VisitInput = {
  visitedAt: string
  styleName: string
  stylistId: string | null
  services: Service[]
  colourFormula: string | null
  productsUsed: string | null
  notes: string | null
  clientRating: number | null
}

const enc = encodeURIComponent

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
    queryFn: () => apiGet<Client>(`/api/clients/${enc(clientId)}`),
  })
}

/** A client's visits, newest first. */
export function useClientVisits(clientId: string) {
  return useInfiniteQuery({
    queryKey: ['clients', clientId, 'visits'],
    queryFn: ({ pageParam }) =>
      apiGet<Page<Visit>>(`/api/clients/${enc(clientId)}/visits`, { cursor: pageParam }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  })
}

/** All of a client's photos, newest first (empty without photo consent). */
export function useClientPhotos(clientId: string) {
  return useQuery({
    queryKey: ['clients', clientId, 'photos'],
    queryFn: () => apiGet<Photo[]>(`/api/clients/${enc(clientId)}/photos`),
  })
}

/** Most client changes show up in the list, the profile, visits and photos: refresh them all. */
function useRefreshClients() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: ['clients'] })
}

export function useCreateClient() {
  const refresh = useRefreshClients()
  return useMutation({
    mutationFn: (input: ClientInput) => apiSend<Client>('POST', '/api/clients', input),
    onSuccess: refresh,
  })
}

export function useUpdateClient(clientId: string) {
  const refresh = useRefreshClients()
  return useMutation({
    mutationFn: (input: ClientInput) => apiSend<Client>('PUT', `/api/clients/${enc(clientId)}`, input),
    onSuccess: refresh,
  })
}

/** Erases the client with all their visits, photos and style ideas. */
export function useDeleteClient(clientId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => apiSend('DELETE', `/api/clients/${enc(clientId)}`),
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: ['clients', clientId] })
      return queryClient.invalidateQueries({ queryKey: ['clients'] })
    },
  })
}

export function useSaveVisit(clientId: string) {
  const refresh = useRefreshClients()
  return useMutation({
    mutationFn: ({ visitId, input }: { visitId: string | null; input: VisitInput }) =>
      visitId
        ? apiSend<Visit>('PUT', `/api/visits/${enc(visitId)}`, input)
        : apiSend<Visit>('POST', `/api/clients/${enc(clientId)}/visits`, input),
    onSuccess: refresh,
  })
}

export function useDeleteVisit() {
  const refresh = useRefreshClients()
  return useMutation({
    mutationFn: (visitId: string) => apiSend('DELETE', `/api/visits/${enc(visitId)}`),
    onSuccess: refresh,
  })
}

export function useUploadPhoto(clientId: string) {
  const refresh = useRefreshClients()
  return useMutation({
    mutationFn: ({ file, kind, visitId }: { file: File; kind: PhotoKind; visitId: string | null }) => {
      const form = new FormData()
      form.append('file', file)
      form.append('kind', kind)
      if (visitId) form.append('visitId', visitId)
      return apiSend<Photo>('POST', `/api/clients/${enc(clientId)}/photos`, form)
    },
    onSuccess: refresh,
  })
}

/** Deletes the photo, its file, and any style ideas made from it. */
export function useDeletePhoto() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (photoId: string) => apiSend('DELETE', `/api/photos/${enc(photoId)}`),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['clients'] }),
        queryClient.invalidateQueries({ queryKey: ['recommendations'] }),
      ]),
  })
}
