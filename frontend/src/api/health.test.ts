import { AxiosError, CanceledError, type AxiosAdapter } from 'axios'

import { afterEach, describe, expect, it, vi } from 'vitest'

import { ZodError } from 'zod'

import { apiClient } from '@/api/client'

import { getBackendHealth, HEALTH_ENDPOINT, healthResponseSchema } from '@/api/health'

import { normalizeApiError } from '@/api/errors'

import { queryKeys } from '@/app/queryKeys'

import { shouldRetryQuery } from '@/app/queryClient'

afterEach(() => {
  vi.restoreAllMocks()
})

describe('Health response schema', () => {
  it.each(['UP', 'DOWN', 'OUT_OF_SERVICE', 'UNKNOWN'])('accepts status %s', (status) => {
    expect(healthResponseSchema.parse({ status })).toEqual({ status })
  })

  it('accepts health groups', () => {
    const response = {
      status: 'UP',
      groups: ['liveness', 'readiness'],
    }

    expect(healthResponseSchema.parse(response)).toEqual(response)
  })

  it('accepts responses without groups', () => {
    expect(
      healthResponseSchema.parse({
        status: 'UP',
      }),
    ).toEqual({
      status: 'UP',
    })
  })

  it.each([
    {},
    { status: 123 },
    { status: 'INVALID' },
    { status: null },
    { status: 'UP', groups: 'readiness' },
    { status: 'UP', groups: [123] },
    null,
  ])('rejects invalid response %#', (response) => {
    expect(healthResponseSchema.safeParse(response).success).toBe(false)
  })

  it('strips unknown response properties', () => {
    const result = healthResponseSchema.parse({
      status: 'UP',
      internalDetails: 'Sensitive information',
    })

    expect(result).toEqual({
      status: 'UP',
    })
  })
})

describe('Backend health API', () => {
  it('uses the correct health endpoint', () => {
    expect(HEALTH_ENDPOINT).toBe('/actuator/health')
  })

  it('constructs the health URL outside the API prefix', () => {
    expect(
      apiClient.getUri({
        url: HEALTH_ENDPOINT,
        baseURL: '/',
      }),
    ).toBe('/actuator/health')
  })

  it('returns a validated backend response', async () => {
    const data = {
      status: 'UP',
      groups: ['liveness', 'readiness'],
    }

    const adapter: AxiosAdapter = async (config) => {
      expect(config.method).toBe('get')
      expect(config.url).toBe(HEALTH_ENDPOINT)
      expect(config.baseURL).toBe('/')

      return {
        data,
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      }
    }

    const originalAdapter = apiClient.defaults.adapter

    try {
      apiClient.defaults.adapter = adapter

      await expect(getBackendHealth()).resolves.toEqual(data)
    } finally {
      apiClient.defaults.adapter = originalAdapter
    }
  })

  it('passes AbortSignal to Axios', async () => {
    const controller = new AbortController()

    const spy = vi.spyOn(apiClient, 'get').mockResolvedValue({
      data: { status: 'UP' },
    })

    await getBackendHealth(controller.signal)

    expect(spy).toHaveBeenCalledWith(HEALTH_ENDPOINT, {
      baseURL: '/',
      signal: controller.signal,
    })
  })

  it('rejects malformed backend responses', async () => {
    vi.spyOn(apiClient, 'get').mockResolvedValue({
      data: { status: 123 },
    })

    await expect(getBackendHealth()).rejects.toBeInstanceOf(ZodError)
  })

  it('does not retry malformed response errors', async () => {
    vi.spyOn(apiClient, 'get').mockResolvedValue({
      data: { status: 'INVALID' },
    })

    const error = await getBackendHealth().catch((error: unknown) => error)

    expect(error).toBeInstanceOf(ZodError)
    expect(shouldRetryQuery(0, error)).toBe(false)
  })

  it('preserves network errors', async () => {
    const error = new AxiosError('Network failure', 'ERR_NETWORK')

    vi.spyOn(apiClient, 'get').mockRejectedValue(error)

    await expect(getBackendHealth()).rejects.toBe(error)

    expect(normalizeApiError(error).kind).toBe('NETWORK')

    expect(shouldRetryQuery(0, error)).toBe(true)
  })

  it('preserves cancellation errors', async () => {
    const error = new CanceledError()

    vi.spyOn(apiClient, 'get').mockRejectedValue(error)

    await expect(getBackendHealth()).rejects.toBe(error)

    expect(normalizeApiError(error).kind).toBe('CANCELLED')

    expect(shouldRetryQuery(0, error)).toBe(false)
  })
})

describe('Backend health query keys', () => {
  it('provides a stable health query key', () => {
    expect(queryKeys.health.all).toEqual(['health'])

    expect(queryKeys.health.backend()).toEqual(['health', 'backend'])
  })

  it('preserves existing foundation query keys', () => {
    expect(queryKeys.foundation.all).toEqual(['foundation'])

    expect(queryKeys.foundation.verification()).toEqual(['foundation', 'verification'])
  })
})
