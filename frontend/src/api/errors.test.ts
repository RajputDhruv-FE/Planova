import {
  AxiosError,
  AxiosHeaders,
  CanceledError,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'

import { describe, expect, it } from 'vitest'

import {
  getApiErrorMessage,
  isApiRequestCancelled,
  normalizeApiError,
  type ApiErrorKind,
} from '@/api/errors'

import { shouldRetryQuery } from '@/app/queryClient'

function createHttpError(status: number, data: unknown = {}): AxiosError {
  const config: InternalAxiosRequestConfig = {
    headers: new AxiosHeaders(),
  }

  const response: AxiosResponse = {
    data,
    status,
    statusText: 'Test error',
    headers: {},
    config,
  }

  return new AxiosError(
    'HTTP request failed',
    status >= 500 ? 'ERR_BAD_RESPONSE' : 'ERR_BAD_REQUEST',
    config,
    undefined,
    response,
  )
}

describe('Centralized API error handling', () => {
  const httpCases: Array<[number, ApiErrorKind]> = [
    [400, 'VALIDATION'],
    [401, 'UNAUTHORIZED'],
    [403, 'FORBIDDEN'],
    [404, 'NOT_FOUND'],
    [408, 'TIMEOUT'],
    [409, 'CONFLICT'],
    [422, 'VALIDATION'],
    [429, 'RATE_LIMITED'],
    [500, 'SERVER'],
    [501, 'SERVER'],
    [502, 'SERVER'],
    [503, 'SERVER'],
    [504, 'SERVER'],
    [418, 'HTTP'],
    [599, 'SERVER'],
    [600, 'HTTP'],
  ]

  it.each(httpCases)('classifies HTTP %i as %s', (status, kind) => {
    const result = normalizeApiError(createHttpError(status))

    expect(result.kind).toBe(kind)
    expect(result.status).toBe(status)
    expect(result.message.length).toBeGreaterThan(0)
  })

  it('classifies network failures', () => {
    const error = new AxiosError('Network failure', 'ERR_NETWORK')

    const result = normalizeApiError(error)

    expect(result.kind).toBe('NETWORK')
    expect(result.status).toBeUndefined()
  })

  it.each(['ECONNABORTED', 'ETIMEDOUT'])('classifies %s as a timeout', (code) => {
    const error = new AxiosError('Timeout', code)

    expect(normalizeApiError(error).kind).toBe('TIMEOUT')
  })

  it('classifies Axios cancellation', () => {
    const error = new CanceledError()

    expect(normalizeApiError(error).kind).toBe('CANCELLED')
  })

  it('classifies ERR_CANCELED', () => {
    const error = new AxiosError('Cancelled', 'ERR_CANCELED')

    expect(normalizeApiError(error).kind).toBe('CANCELLED')
  })

  it('classifies unrecognized Axios errors', () => {
    const error = new AxiosError('Unknown Axios failure', 'ERR_BAD_OPTION')

    expect(normalizeApiError(error).kind).toBe('UNKNOWN')
  })

  it.each([new Error('Unexpected failure'), null, undefined, 'Unexpected string'])(
    'handles non-Axios errors safely',
    (error) => {
      const result = normalizeApiError(error)

      expect(result.kind).toBe('UNKNOWN')
      expect(result.status).toBeUndefined()
    },
  )

  it('does not expose sensitive server details', () => {
    const error = createHttpError(500, {
      message: 'Sensitive database exception',
      stackTrace: 'Internal stack trace',
      password: 'example-secret',
    })

    const result = normalizeApiError(error)
    const serialized = JSON.stringify(result)

    expect(result.kind).toBe('SERVER')

    expect(serialized).not.toContain('Sensitive database exception')

    expect(serialized).not.toContain('Internal stack trace')

    expect(serialized).not.toContain('example-secret')

    expect(Object.keys(result).sort()).toEqual(['kind', 'message', 'status'])
  })

  it('returns a safe user-facing error message', () => {
    const error = createHttpError(403)

    expect(getApiErrorMessage(error)).toBe('You do not have permission to perform this action.')
  })

  it('identifies cancelled and non-cancelled requests', () => {
    expect(isApiRequestCancelled(new CanceledError())).toBe(true)

    expect(isApiRequestCancelled(createHttpError(500))).toBe(false)
  })

  it('preserves original errors and retry compatibility', () => {
    const error = createHttpError(503)
    const originalResponse = error.response
    const originalMessage = error.message

    const normalized = normalizeApiError(error)

    expect(normalized.kind).toBe('SERVER')
    expect(error.response).toBe(originalResponse)
    expect(error.message).toBe(originalMessage)

    expect(shouldRetryQuery(0, error)).toBe(true)
    expect(shouldRetryQuery(2, error)).toBe(false)

    expect(shouldRetryQuery(0, createHttpError(401))).toBe(false)

    expect(shouldRetryQuery(0, createHttpError(429))).toBe(false)

    expect(shouldRetryQuery(0, new CanceledError())).toBe(false)
  })
})
