import { QueryClient } from '@tanstack/react-query'
import { isAxiosError, isCancel } from 'axios'

export const QUERY_STALE_TIME = 60_000
export const QUERY_GC_TIME = 300_000
export const MAX_QUERY_RETRIES = 2

const retryableStatuses = new Set([408, 500, 502, 503, 504])

const retryableNetworkCodes = new Set(['ERR_NETWORK', 'ECONNABORTED', 'ETIMEDOUT'])

export function shouldRetryQuery(failureCount: number, error: unknown): boolean {
  if (failureCount >= MAX_QUERY_RETRIES) {
    return false
  }

  if (isCancel(error)) {
    return false
  }

  if (!isAxiosError(error)) {
    return false
  }

  if (error.code === 'ERR_CANCELED') {
    return false
  }

  const status = error.response?.status

  if (status !== undefined) {
    return retryableStatuses.has(status)
  }

  return retryableNetworkCodes.has(error.code ?? '')
}

export function queryRetryDelay(attemptIndex: number): number {
  return Math.min(1000 * 2 ** attemptIndex, 30_000)
}

export function createAppQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: QUERY_STALE_TIME,
        gcTime: QUERY_GC_TIME,
        retry: shouldRetryQuery,
        retryDelay: queryRetryDelay,
        refetchOnWindowFocus: true,
        refetchOnReconnect: true,
        refetchOnMount: true,
        refetchInterval: false,
      },
      mutations: {
        retry: false,
      },
    },
  })
}

export const queryClient = createAppQueryClient()
