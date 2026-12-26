import { isAxiosError } from 'axios'
import { z } from 'zod'
import { store } from '@/app/store'
import { queryClient } from '@/app/queryClient'
import { queryKeys } from '@/app/queryKeys'
import { sessionChanged } from '@/features/session'
import { apiClient } from './client'
import { profile, registration } from './registration'

export const credentials = registration.pick({ email: true, password: true })
const responseSchema = z.object({
  tokenType: z.literal('Bearer'),
  accessToken: z.string().min(1),
  expiresIn: z.literal(900),
})

// Only a hint survives reload. Never put credentials in Redux or browser storage.
const hint = 'planova.session'
let token: string | undefined
let generation = 0
let signingIn = false
let rotation: Promise<void> | undefined
let timer: ReturnType<typeof setTimeout> | undefined

function remember(active: boolean) {
  try {
    if (active) sessionStorage.setItem(hint, '1')
    else sessionStorage.removeItem(hint)
  } catch {
    // Storage may be unavailable in private browsing.
  }
}

function expire(status: 'anonymous' | 'expired' = 'expired') {
  generation++
  clearTimeout(timer)
  token = undefined
  remember(false)
  store.dispatch(sessionChanged(status))
  queryClient.removeQueries({ queryKey: queryKeys.profile })
}

// Serialize cookie changes and authenticated writes, including timer-driven rotations.
let pending: Promise<void> = Promise.resolve()
function serialize<T>(operation: () => Promise<T>) {
  const started = generation
  const next = pending.then(() => {
    if (started !== generation || !token) throw new Error('Session ended')
    return operation()
  })
  pending = next.then(
    () => undefined,
    () => undefined,
  )
  return next
}

type GoogleCredential = { challengeId: string; idToken: string }
async function issue(
  path: '/auth/login' | '/auth/refresh' | '/auth/google',
  body?: z.output<typeof credentials> | GoogleCredential,
) {
  const response = await apiClient.post<unknown>(path, body, { withCredentials: true })
  const result = responseSchema.safeParse(response.data)
  if (response.status !== 200 || !result.success) throw new Error('Invalid session response')
  token = result.data.accessToken
  remember(true)
  clearTimeout(timer)
  timer = setTimeout(() => {
    void rotate().catch(() => undefined)
  }, result.data.expiresIn * 1000)
  store.dispatch(sessionChanged('active'))
}

function rotate(restoring = false) {
  async function refresh() {
    try {
      await issue('/auth/refresh')
    } catch {
      expire()
      throw new Error('Sign in again')
    }
  }
  rotation ??= (restoring ? refresh() : serialize(refresh)).finally(() => {
    rotation = undefined
  })
  return rotation
}

export function restoreSession() {
  try {
    if (sessionStorage.getItem(hint) !== '1') return
  } catch {
    return
  }
  store.dispatch(sessionChanged('restoring'))
  void rotate(true).catch(() => undefined)
}

export async function getProfile(signal: AbortSignal) {
  return profile.parse(await authenticatedGet('/auth/me', signal))
}

export function updateName(name: string, version: number) {
  return serialize(async () => {
    try {
      const response = await apiClient.patch<unknown>(
        '/auth/me',
        { name, version },
        { headers: { Authorization: 'Bearer ' + token } },
      )
      return profile.parse(response.data)
    } catch (error) {
      if (isAxiosError(error) && error.response?.status === 401) expire()
      throw error
    }
  })
}

export function changePassword(currentPassword: string, newPassword: string) {
  return serialize(async () => {
    try {
      const response = await apiClient.post(
        '/auth/change-password',
        { currentPassword, newPassword },
        {
          headers: { Authorization: 'Bearer ' + token },
          withCredentials: true,
        },
      )
      if (response.status !== 204) throw new Error('Unexpected response')
      expire('anonymous')
    } catch (error) {
      if (isAxiosError(error) && error.response?.status === 401) expire()
      return isAxiosError(error) && error.response?.data?.code === 'CURRENT_PASSWORD_INVALID'
        ? 'incorrect'
        : 'failed'
    }
  })
}

export function logout() {
  return serialize(async () => {
    const response = await apiClient.post('/auth/logout', undefined, { withCredentials: true })
    if (response.status !== 204) throw new Error('Unexpected response')
    expire('anonymous')
  })
}

// Axios errors can retain the submitted password. Expose only the mapped status.
function loginFailure(status?: number) {
  if (status === 401) return new Error('Email or password is incorrect.')
  if (status === 403)
    return new Error(
      'Sign-in is unavailable from this address. Check the site address and connection.',
    )
  if (status === 400) return new Error('Check your email and password and try again.')
  return new Error('Could not sign in. Check your connection and try again.')
}

export async function googleChallenge(signal: AbortSignal) {
  const response = await apiClient.post<unknown>('/auth/google/challenge', undefined, {
    withCredentials: true,
    signal,
  })
  return z
    .object({
      challengeId: z.string().regex(/^[A-Za-z0-9_-]{43}$/),
      nonce: z.string().regex(/^[A-Za-z0-9_-]{43}$/),
      expiresIn: z.literal(300),
    })
    .parse(response.data)
}

export async function signIn(input: z.output<typeof credentials> | GoogleCredential) {
  if (signingIn || rotation || token) throw new Error('A session is already active or starting.')
  signingIn = true
  try {
    if ('idToken' in input) await issue('/auth/google', input)
    else await issue('/auth/login', input)
  } catch (error) {
    throw signInError(error, 'idToken' in input)
  } finally {
    signingIn = false
  }
}

// A raw Axios error can retain a password or ID token in the request body.
function signInError(error: unknown, google: boolean) {
  const status = isAxiosError(error) ? error.response?.status : undefined
  if (status === 429) {
    const seconds = Number(
      isAxiosError(error) ? error.response?.headers?.['retry-after'] : undefined,
    )
    return new Error(
      Number.isInteger(seconds) && seconds > 0
        ? `Too many attempts. Try again in ${seconds} seconds.`
        : 'Too many attempts. Please wait before trying again.',
    )
  }
  if (google) {
    if (status === 409) return new Error('Use your existing sign-in method for this email.')
    if (status === 422)
      return new Error('This Google profile is not eligible. Use email registration.')
    if (status === 401)
      return new Error('Google sign-in expired or was rejected. Please start again.')
    return new Error('Google sign-in is unavailable. Please try again later.')
  }
  return loginFailure(status)
}

// Replay only authenticated reads, never a login, rotation or business write.
export async function authenticatedGet(path: string, signal?: AbortSignal): Promise<unknown> {
  if (rotation) await rotation
  const original = token
  const started = generation
  if (!original) throw new Error('Sign in again')
  async function read(access: string) {
    const response = await apiClient.get<unknown>(path, {
      signal,
      headers: { Authorization: 'Bearer ' + access },
    })
    if (started !== generation) throw new Error('Session changed')
    return response.data
  }
  try {
    return await read(original)
  } catch (error) {
    if (!isAxiosError(error) || error.response?.status !== 401 || signal?.aborted) throw error
    if (original === token) await rotate()
    const replacement = token
    if (!replacement || started !== generation) throw error
    try {
      return await read(replacement)
    } catch (retryError) {
      if (replacement === token && isAxiosError(retryError) && retryError.response?.status === 401)
        expire()
      throw retryError
    }
  }
}
