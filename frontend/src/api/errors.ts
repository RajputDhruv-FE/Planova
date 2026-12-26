import { isAxiosError, isCancel } from 'axios'

export type ApiErrorKind =
  | 'CANCELLED'
  | 'NETWORK'
  | 'TIMEOUT'
  | 'VALIDATION'
  | 'UNAUTHORIZED'
  | 'FORBIDDEN'
  | 'NOT_FOUND'
  | 'CONFLICT'
  | 'RATE_LIMITED'
  | 'SERVER'
  | 'HTTP'
  | 'UNKNOWN'

export interface NormalizedApiError {
  readonly kind: ApiErrorKind
  readonly message: string
  readonly status?: number
}

const ERROR_MESSAGES: Record<ApiErrorKind, string> = {
  CANCELLED: 'The request was cancelled.',

  NETWORK: 'Unable to connect to the server. Check your internet connection.',

  TIMEOUT: 'The request took too long. Please try again.',

  VALIDATION: 'The submitted information is invalid. Please check your input.',

  UNAUTHORIZED: 'Authentication is required. Please sign in.',

  FORBIDDEN: 'You do not have permission to perform this action.',

  NOT_FOUND: 'The requested resource could not be found.',

  CONFLICT: 'The request conflicts with the current resource state.',

  RATE_LIMITED: 'Too many requests. Please try again later.',

  SERVER: 'The server encountered an error. Please try again later.',

  HTTP: 'The request could not be completed.',

  UNKNOWN: 'An unexpected error occurred. Please try again.',
}

function createNormalizedError(kind: ApiErrorKind, status?: number): NormalizedApiError {
  return {
    kind,
    message: ERROR_MESSAGES[kind],
    ...(status !== undefined ? { status } : {}),
  }
}

function classifyHttpStatus(status: number): ApiErrorKind {
  switch (status) {
    case 400:
    case 422:
      return 'VALIDATION'

    case 401:
      return 'UNAUTHORIZED'

    case 403:
      return 'FORBIDDEN'

    case 404:
      return 'NOT_FOUND'

    case 408:
      return 'TIMEOUT'

    case 409:
      return 'CONFLICT'

    case 429:
      return 'RATE_LIMITED'

    default:
      if (status >= 500 && status <= 599) {
        return 'SERVER'
      }

      return 'HTTP'
  }
}

export function normalizeApiError(error: unknown): NormalizedApiError {
  if (isCancel(error)) {
    return createNormalizedError('CANCELLED')
  }

  if (!isAxiosError(error)) {
    return createNormalizedError('UNKNOWN')
  }

  if (error.code === 'ERR_CANCELED') {
    return createNormalizedError('CANCELLED')
  }

  const status = error.response?.status

  if (status !== undefined) {
    return createNormalizedError(classifyHttpStatus(status), status)
  }

  if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
    return createNormalizedError('TIMEOUT')
  }

  if (error.code === 'ERR_NETWORK') {
    return createNormalizedError('NETWORK')
  }

  return createNormalizedError('UNKNOWN')
}

export function getApiErrorMessage(error: unknown): string {
  return normalizeApiError(error).message
}

export function isApiRequestCancelled(error: unknown): boolean {
  return normalizeApiError(error).kind === 'CANCELLED'
}
