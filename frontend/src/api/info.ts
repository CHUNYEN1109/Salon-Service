import { useQuery } from '@tanstack/react-query'
import { apiGet } from './client'

export type ApiInfo = { name: string; status: string }

export function useApiInfo() {
  return useQuery({
    queryKey: ['api-info'],
    queryFn: () => apiGet<ApiInfo>('/api/public/info'),
    retry: false,
  })
}
