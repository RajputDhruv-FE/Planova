import { z } from 'zod'

import { apiClient } from '@/api/client'

export const HEALTH_ENDPOINT = '/actuator/health'

export const healthResponseSchema = z.object({
  status: z.enum(['UP', 'DOWN', 'OUT_OF_SERVICE', 'UNKNOWN']),

  groups: z.array(z.string()).optional(),
})

export type HealthResponse = z.infer<typeof healthResponseSchema>

export async function getBackendHealth(signal?: AbortSignal): Promise<HealthResponse> {
  const response = await apiClient.get<unknown>(HEALTH_ENDPOINT, {
    baseURL: '/',
    signal,
  })

  return healthResponseSchema.parse(response.data)
}
