import { apiClient } from './client'

export async function googleAvailable(signal: AbortSignal) {
  const response = await apiClient.get<{ google?: unknown }>('/auth/providers', { signal })
  return response.data.google === true
}

export function googleStart(popup?: string) {
  const base = import.meta.env.DEV ? 'http://localhost:8080' : window.location.origin
  const url = new URL('/oauth2/authorization/google', base)
  if (popup) url.searchParams.set('popup', popup)
  return url.href
}

const messages = {
  cancelled: 'Google sign-in was cancelled.',
  expired: 'Your sign-in request expired. Please start again.',
  authentication_failed: 'Google sign-in failed. Please try again.',
  account_conflict: 'Use your existing sign-in method for this email.',
  profile_incomplete: 'This Google profile is not eligible. Use email registration.',
  rate_limited: 'Too many attempts. Please wait before trying again.',
  provider_unavailable: 'Google sign-in is temporarily unavailable.',
}

export function googleError(result: unknown) {
  if (typeof result !== 'string' || !Object.hasOwn(messages, result))
    return messages.authentication_failed
  return messages[result as keyof typeof messages]
}

export function popupResult(event: MessageEvent, popup: Window, id: string) {
  if (event.origin !== window.location.origin || event.source !== popup) return
  const data: unknown = event.data
  if (
    !data ||
    typeof data !== 'object' ||
    !('type' in data) ||
    data.type !== 'planova-google' ||
    !('attempt' in data) ||
    data.attempt !== id ||
    !('result' in data) ||
    typeof data.result !== 'string'
  )
    return
  return data.result
}
