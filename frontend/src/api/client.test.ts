import { AxiosError, CanceledError, isAxiosError, isCancel, type AxiosAdapter } from 'axios'

import { describe, expect, it, vi } from 'vitest'

import { API_BASE_URL, API_TIMEOUT_MS, apiClient, createApiClient } from '@/api/client'

import { shouldRetryQuery } from '@/app/queryClient'

describe('Centralized Axios client', () => {
  it('uses the correct API base URL', () => {
    expect(API_BASE_URL).toBe('/api/v1')
    expect(apiClient.defaults.baseURL).toBe('/api/v1')
  })

  it('uses a 30-second timeout', () => {
    expect(API_TIMEOUT_MS).toBe(30_000)
    expect(apiClient.defaults.timeout).toBe(30_000)
  })

  it('accepts JSON responses', () => {
    expect(apiClient.defaults.headers.common.Accept).toBe('application/json')
  })

  it('does not enable cross-origin credentials', () => {
    expect(apiClient.defaults.withCredentials).toBe(false)
  })

  it('disables absolute URL overrides', () => {
    expect(apiClient.defaults.allowAbsoluteUrls).toBe(false)
  })

  it('does not force a global content type', () => {
    expect(apiClient.defaults.headers.common['Content-Type']).toBeUndefined()
  })

  it('creates independent client instances', () => {
    const first = createApiClient()
    const second = createApiClient()

    expect(first).not.toBe(second)
    expect(first).not.toBe(apiClient)

    first.defaults.timeout = 1000

    expect(second.defaults.timeout).toBe(API_TIMEOUT_MS)
    expect(apiClient.defaults.timeout).toBe(API_TIMEOUT_MS)
  })

  it('constructs relative API URLs correctly', () => {
    expect(
      apiClient.getUri({
        url: '/projects',
      }),
    ).toBe('/api/v1/projects')
  })

  it('does not let absolute URLs replace the base URL', () => {
    expect(
      apiClient.getUri({
        url: 'https://example.com/projects',
      }),
    ).toBe('/api/v1/https://example.com/projects')
  })

  it('supports query parameters', () => {
    expect(
      apiClient.getUri({
        url: '/tasks',
        params: {
          page: 1,
          size: 20,
        },
      }),
    ).toBe('/api/v1/tasks?page=1&size=20')
  })

  it('supports GET requests', async () => {
    const client = createApiClient()

    const adapter: AxiosAdapter = async (config) => {
      expect(config.method).toBe('get')
      expect(config.url).toBe('/projects')
      expect(config.baseURL).toBe(API_BASE_URL)
      expect(config.timeout).toBe(API_TIMEOUT_MS)
      expect(config.headers.get('Accept')).toBe('application/json')

      return {
        data: [{ id: 1, name: 'Test Project' }],
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      }
    }

    const response = await client.get('/projects', {
      adapter,
    })

    expect(response.status).toBe(200)
    expect(response.data).toEqual([{ id: 1, name: 'Test Project' }])
  })

  it('supports JSON POST requests', async () => {
    const client = createApiClient()

    const payload = {
      name: 'Test Project',
    }

    const adapter: AxiosAdapter = async (config) => {
      expect(config.method).toBe('post')
      expect(config.url).toBe('/projects')

      expect(JSON.parse(config.data)).toEqual(payload)

      expect(config.headers.get('Content-Type')).toContain('application/json')

      return {
        data: { id: 1, ...payload },
        status: 201,
        statusText: 'Created',
        headers: {},
        config,
      }
    }

    const response = await client.post('/projects', payload, { adapter })

    expect(response.status).toBe(201)
    expect(response.data.id).toBe(1)
  })

  it('passes AbortSignal to the request adapter', async () => {
    const client = createApiClient()
    const controller = new AbortController()

    const adapter: AxiosAdapter = async (config) => {
      expect(config.signal).toBe(controller.signal)

      return {
        data: {},
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      }
    }

    await client.get('/projects', {
      signal: controller.signal,
      adapter,
    })
  })

  it('rejects already cancelled requests', async () => {
    const client = createApiClient()
    const controller = new AbortController()

    const adapter = vi.fn<AxiosAdapter>()

    controller.abort()

    const error = await client
      .get('/projects', {
        signal: controller.signal,
        adapter,
      })
      .catch((error: unknown) => error)

    expect(isCancel(error)).toBe(true)
    expect(error).toBeInstanceOf(CanceledError)
    expect(adapter).not.toHaveBeenCalled()
    expect(shouldRetryQuery(0, error)).toBe(false)
  })

  it('preserves Axios errors and query retry compatibility', async () => {
    const client = createApiClient()

    const networkError = new AxiosError('Network error', 'ERR_NETWORK')

    const adapter = vi.fn<AxiosAdapter>().mockRejectedValue(networkError)

    const error = await client.get('/projects', { adapter }).catch((error: unknown) => error)

    expect(error).toBe(networkError)
    expect(isAxiosError(error)).toBe(true)
    expect(shouldRetryQuery(0, error)).toBe(true)
    expect(shouldRetryQuery(2, error)).toBe(false)
  })

  it('does not automatically retry failed requests', async () => {
    const client = createApiClient()

    const adapter = vi
      .fn<AxiosAdapter>()
      .mockRejectedValue(new AxiosError('Request timed out', 'ECONNABORTED'))

    await expect(client.get('/projects', { adapter })).rejects.toMatchObject({
      code: 'ECONNABORTED',
    })

    expect(adapter).toHaveBeenCalledTimes(1)
  })
})
