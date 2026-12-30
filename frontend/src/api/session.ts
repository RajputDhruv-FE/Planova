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
  queryClient.removeQueries({ queryKey: queryKeys.workspaces })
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

async function issue(path: '/auth/login' | '/auth/refresh', body?: z.output<typeof credentials>) {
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

// Serialize writes with rotation and logout. Never retry a business mutation.
export function workspaceWrite(
  method: 'post' | 'patch' | 'delete',
  suffix: string,
  data?: unknown,
) {
  return authenticatedWrite(method, '/workspaces' + suffix, data)
}

export function acceptLink(token: string) {
  return authenticatedWrite('post', '/invites/accept', { token })
}

export function authenticatedWrite(
  method: 'post' | 'patch' | 'delete',
  url: string,
  data?: unknown,
) {
  return serialize(async () => {
    try {
      const response = await apiClient.request<unknown>({
        method,
        url,
        data,
        headers: { Authorization: 'Bearer ' + token },
      })
      return { status: response.status, data: response.data }
    } catch (error) {
      if (isAxiosError(error) && error.response?.status === 401) expire()
      throw error
    }
  })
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

export function completeGoogleSession() {
  if (signingIn || token)
    return Promise.reject(new Error('A session is already active or starting.'))
  store.dispatch(sessionChanged('restoring'))
  return rotate(true)
}

export async function signIn(input: z.output<typeof credentials>) {
  if (signingIn || rotation || token) throw new Error('A session is already active or starting.')
  signingIn = true
  try {
    await issue('/auth/login', input)
  } catch (error) {
    throw signInError(error)
  } finally {
    signingIn = false
  }
}

// A raw Axios error can retain a password in the request body.
function signInError(error: unknown) {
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
