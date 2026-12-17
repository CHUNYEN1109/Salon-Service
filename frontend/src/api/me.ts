import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiGet, apiSend } from './client'

export type Me = {
  staffId: string
  email: string
  displayName: string
  role: 'OWNER' | 'STYLIST'
  salon: { id: string; name: string; plan: string }
}

export type StaffMember = { id: string; displayName: string }

/** The signed-in staff member. 403 means they have no active staff membership (yet). */
export function useMe() {
  return useQuery({ queryKey: ['me'], queryFn: () => apiGet<Me>('/api/me'), retry: false })
}

/** Creates a salon with the signed-in user as its owner (first login only). */
export function useCreateSalon() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (name: string) => apiSend<Me>('POST', '/api/onboarding/salon', { name }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['me'] }),
  })
}

/** Active colleagues, for the "stylist" picker on visits. */
export function useStaff() {
  return useQuery({ queryKey: ['staff'], queryFn: () => apiGet<StaffMember[]>('/api/staff') })
}
