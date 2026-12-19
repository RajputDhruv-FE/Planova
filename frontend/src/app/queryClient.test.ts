import { AxiosError, CanceledError } from 'axios'
import type { AxiosResponse } from 'axios'
import { describe, expect, it, vi } from 'vitest'

import {
  createAppQueryClient,
  shouldRetryQuery,
  queryRetryDelay,
  QUERY_STALE_TIME,
  QUERY_GC_TIME,
} from './queryClient'

import { queryKeys } from './queryKeys'

function httpError(status: number): AxiosError {
  return new AxiosError(`HTTP ${status}`, 'ERR_BAD_RESPONSE', undefined, undefined, {
    status,
  } as AxiosResponse)
}

describe('query retry policy', () => {
  it.each([408, 500, 502, 503, 504])('retries HTTP %i', (status) => {
    expect(shouldRetryQuery(0, httpError(status))).toBe(true)
  })

  it.each([400, 401, 403, 404, 409, 422, 429])('does not retry HTTP %i', (status) => {
    expect(shouldRetryQuery(0, httpError(status))).toBe(false)
  })

  it.each(['ERR_NETWORK', 'ECONNABORTED', 'ETIMEDOUT'])('retries network failure %s', (code) => {
    const error = new AxiosError('Network failure', code)

    expect(shouldRetryQuery(0, error)).toBe(true)
  })

  it('allows the second retry', () => {
    expect(shouldRetryQuery(1, httpError(503))).toBe(true)
  })

  it('stops after two retries', () => {
    expect(shouldRetryQuery(2, httpError(503))).toBe(false)
  })

  it('does not retry cancelled requests', () => {
    expect(shouldRetryQuery(0, new CanceledError('Cancelled'))).toBe(false)
  })

  it('does not retry the cancellation error code', () => {
    expect(shouldRetryQuery(0, new AxiosError('Cancelled', 'ERR_CANCELED'))).toBe(false)
  })

  it('does not retry unknown application errors', () => {
    expect(shouldRetryQuery(0, new Error('Application error'))).toBe(false)
  })

  it('does not retry unknown Axios errors', () => {
    expect(shouldRetryQuery(0, new AxiosError('Invalid configuration', 'ERR_BAD_OPTION'))).toBe(
      false,
    )
  })

  it('does not retry Axios errors without a recognized code', () => {
    expect(shouldRetryQuery(0, new AxiosError('Unknown error'))).toBe(false)
  })

  it('handles null errors safely', () => {
    expect(shouldRetryQuery(0, null)).toBe(false)
  })

  it('uses exponential retry delays', () => {
    expect(queryRetryDelay(0)).toBe(1000)
    expect(queryRetryDelay(1)).toBe(2000)
    expect(queryRetryDelay(2)).toBe(4000)
  })

  it('caps retry delays at 30 seconds', () => {
    expect(queryRetryDelay(10)).toBe(30_000)
  })
})

describe('application query client', () => {
  it('configures the expected query defaults', () => {
    const client = createAppQueryClient()

    try {
      expect(client.getDefaultOptions().queries).toMatchObject({
        staleTime: QUERY_STALE_TIME,
        gcTime: QUERY_GC_TIME,
        retry: shouldRetryQuery,
        retryDelay: queryRetryDelay,
        refetchOnWindowFocus: true,
        refetchOnReconnect: true,
        refetchOnMount: true,
        refetchInterval: false,
      })
    } finally {
      client.clear()
    }
  })

  it('disables mutation retries', () => {
    const client = createAppQueryClient()

    try {
      expect(client.getDefaultOptions().mutations?.retry).toBe(false)
    } finally {
      client.clear()
    }
  })

  it('creates independent query caches', () => {
    const first = createAppQueryClient()
    const second = createAppQueryClient()

    try {
      first.setQueryData(queryKeys.foundation.verification(), 'verified')

      expect(first.getQueryData(queryKeys.foundation.verification())).toBe('verified')

      expect(second.getQueryData(queryKeys.foundation.verification())).toBeUndefined()
    } finally {
      first.clear()
      second.clear()
    }
  })

  it('reuses fresh cached query results', async () => {
    const client = createAppQueryClient()
    const queryFn = vi.fn(async () => 'verified')

    try {
      const options = {
        queryKey: queryKeys.foundation.verification(),
        queryFn,
      }

      expect(await client.fetchQuery(options)).toBe('verified')
      expect(await client.fetchQuery(options)).toBe('verified')

      expect(queryFn).toHaveBeenCalledTimes(1)
    } finally {
      client.clear()
    }
  })

  it('refetches invalidated queries', async () => {
    const client = createAppQueryClient()
    const queryFn = vi.fn(async () => 'verified')

    try {
      const options = {
        queryKey: queryKeys.foundation.verification(),
        queryFn,
      }

      await client.fetchQuery(options)

      await client.invalidateQueries({
        queryKey: queryKeys.foundation.all,
      })

      await client.fetchQuery(options)

      expect(queryFn).toHaveBeenCalledTimes(2)
    } finally {
      client.clear()
    }
  })

  it('executes a maximum of three eligible attempts', async () => {
    const client = createAppQueryClient()

    const queryFn = vi.fn(async () => {
      throw httpError(503)
    })

    try {
      await expect(
        client.fetchQuery({
          queryKey: queryKeys.foundation.verification(),
          queryFn,
          retryDelay: 0,
        }),
      ).rejects.toBeInstanceOf(AxiosError)

      expect(queryFn).toHaveBeenCalledTimes(3)
    } finally {
      client.clear()
    }
  })

  it('does not retry unauthorized requests', async () => {
    const client = createAppQueryClient()

    const queryFn = vi.fn(async () => {
      throw httpError(401)
    })

    try {
      await expect(
        client.fetchQuery({
          queryKey: queryKeys.foundation.verification(),
          queryFn,
          retryDelay: 0,
        }),
      ).rejects.toBeInstanceOf(AxiosError)

      expect(queryFn).toHaveBeenCalledTimes(1)
    } finally {
      client.clear()
    }
  })
})

describe('query key factory', () => {
  it('provides the foundation namespace', () => {
    expect(queryKeys.foundation.all).toEqual(['foundation'])
  })

  it('provides stable verification keys', () => {
    expect(queryKeys.foundation.verification()).toEqual(['foundation', 'verification'])

    expect(queryKeys.foundation.verification()).toEqual(queryKeys.foundation.verification())
  })
})
