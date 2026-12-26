import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import contract from '../../../docs/Planova.openapi.json'

const input = { email: 'ada@example.test', password: ' 123456 ' }
const issued = (accessToken: string) => ({
  status: 200,
  data: { accessToken, tokenType: 'Bearer', expiresIn: 900 },
})
const unauthorized = { isAxiosError: true, response: { status: 401 } }

it('coalesces callback completion without a session hint', async () => {
  const { post, store, completeGoogleSession } = await setup()
  post.mockResolvedValueOnce(issued('local'))
  await Promise.all([completeGoogleSession(), completeGoogleSession()])
  expect(post).toHaveBeenCalledTimes(1)
  expect(post).toHaveBeenCalledWith('/auth/refresh', undefined, { withCredentials: true })
  expect(store.getState().session).toBe('active')
  expect(sessionStorage.setItem).toHaveBeenCalledExactlyOnceWith('planova.session', '1')
})

it('clears a failed completion without retrying', async () => {
  const { post, completeGoogleSession, store } = await setup()
  post.mockRejectedValueOnce(unauthorized)
  await expect(completeGoogleSession()).rejects.toThrow('Sign in again')
  expect(post).toHaveBeenCalledTimes(1)
  expect(store.getState().session).toBe('expired')
})

it('retains password login cooldown feedback', async () => {
  const { post, signIn } = await setup()
  post.mockRejectedValueOnce({
    isAxiosError: true,
    response: { status: 429, headers: { 'retry-after': '30' } },
  })
  await expect(signIn(input)).rejects.toThrow('30 seconds')
})

beforeEach(() => {
  vi.resetModules()
  vi.useFakeTimers()
  vi.stubGlobal('sessionStorage', { getItem: vi.fn(), setItem: vi.fn(), removeItem: vi.fn() })
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})
async function setup() {
  const { apiClient } = await import('./client')
  const { store } = await import('@/app/store')
  const session = await import('./session')
  const post = vi.spyOn(apiClient, 'post')
  const get = vi.spyOn(apiClient, 'get')
  return { post, get, store, ...session }
}
it('reads the documented login, session and Google profile examples', async () => {
  const { Login, Session, Profile } = contract.components.schemas
  const { post, get, signIn, getProfile, credentials } = await setup()
  post.mockResolvedValueOnce({ status: 200, data: Session.example })
  await signIn(credentials.parse(Login.example))
  get.mockResolvedValueOnce({ status: 200, data: Profile.example })
  await expect(getProfile(new AbortController().signal)).resolves.toEqual(Profile.example)
  expect(get).toHaveBeenCalledWith(
    '/auth/me',
    expect.objectContaining({
      headers: { Authorization: 'Bearer ' + Session.example.accessToken },
    }),
  )
})
it('keeps tokens out of Redux and storage and coalesces concurrent 401 responses', async () => {
  const { post, get, store, signIn, authenticatedGet } = await setup()
  post.mockResolvedValueOnce(issued('first')).mockResolvedValueOnce(issued('second'))
  await signIn(input)
  expect(post).toHaveBeenCalledWith('/auth/login', input, { withCredentials: true })
  expect(store.getState().session).toBe('active')
  expect(sessionStorage.setItem).toHaveBeenCalledWith('planova.session', '1')
  get
    .mockRejectedValueOnce(unauthorized)
    .mockRejectedValueOnce(unauthorized)
    .mockResolvedValue({ data: 'ok' })
  await expect(
    Promise.all([authenticatedGet('/auth/me'), authenticatedGet('/auth/me')]),
  ).resolves.toEqual(['ok', 'ok'])
  expect(post).toHaveBeenCalledTimes(2)
  expect(post).toHaveBeenLastCalledWith('/auth/refresh', undefined, { withCredentials: true })
  expect(get).toHaveBeenCalledTimes(4)
  expect(get).toHaveBeenLastCalledWith('/auth/me', {
    headers: { Authorization: 'Bearer second' },
    signal: undefined,
  })
})
it('does not repeat a lost rotation or reuse an expired bearer', async () => {
  const { post, get, store, signIn, authenticatedGet } = await setup()
  post.mockResolvedValueOnce(issued('first')).mockRejectedValueOnce(new Error('offline'))
  await signIn(input)
  await vi.advanceTimersByTimeAsync(900000)
  expect(store.getState().session).toBe('expired')
  expect(sessionStorage.removeItem).toHaveBeenCalledWith('planova.session')
  await expect(authenticatedGet('/auth/me')).rejects.toThrow('Sign in again')
  expect(get).not.toHaveBeenCalled()
  expect(post).toHaveBeenCalledTimes(2)
})
it('does not refresh a forbidden request and stops after a second 401', async () => {
  const { post, get, store, signIn, authenticatedGet } = await setup()
  post.mockResolvedValueOnce(issued('first')).mockResolvedValueOnce(issued('second'))
  await signIn(input)
  const forbidden = { isAxiosError: true, response: { status: 403 } }
  get.mockRejectedValueOnce(forbidden).mockRejectedValue(unauthorized)
  await expect(authenticatedGet('/auth/me')).rejects.toBe(forbidden)
  expect(post).toHaveBeenCalledTimes(1)
  await expect(authenticatedGet('/auth/me')).rejects.toBe(unauthorized)
  expect(get).toHaveBeenCalledTimes(3)
  expect(store.getState().session).toBe('expired')
})
it('rejects invalid session payloads and prevents overlapping sign-ins', async () => {
  const { post, store, signIn } = await setup()
  post.mockResolvedValueOnce({ status: 200, data: {} })
  const pending = signIn(input)
  await expect(signIn(input)).rejects.toThrow('already active')
  await expect(pending).rejects.toThrow('Could not sign in')
  expect(store.getState().session).toBe('anonymous')
  expect(post).toHaveBeenCalledTimes(1)
})

it('waits for rotation before signing out and clears cached identity', async () => {
  const { post, store, signIn, logout, authenticatedGet } = await setup()
  const { queryClient } = await import('@/app/queryClient')
  const { queryKeys } = await import('@/app/queryKeys')
  let complete!: () => void
  post
    .mockResolvedValueOnce(issued('old'))
    .mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          complete = () => resolve(issued('new'))
        }),
    )
    .mockResolvedValueOnce({ status: 204 })
  await signIn(input)
  queryClient.setQueryData(queryKeys.profile, { id: '42' })
  await vi.advanceTimersByTimeAsync(900000)
  const end = logout()
  await Promise.resolve()
  expect(post).toHaveBeenCalledTimes(2)
  complete()
  await end
  expect(post).toHaveBeenLastCalledWith('/auth/logout', undefined, { withCredentials: true })
  expect(store.getState().session).toBe('anonymous')
  expect(queryClient.getQueryData(queryKeys.profile)).toBeUndefined()
  await expect(authenticatedGet('/auth/me')).rejects.toThrow()
  await vi.advanceTimersByTimeAsync(900000)
  expect(post).toHaveBeenCalledTimes(3)
})
it('does not rotate or replay an unauthorized profile edit', async () => {
  const { post, store, signIn, updateName } = await setup()
  const { apiClient } = await import('./client')
  const patch = vi.spyOn(apiClient, 'patch').mockRejectedValueOnce(unauthorized)
  post.mockResolvedValueOnce(issued('old'))
  await signIn(input)
  await expect(updateName('Ada', 2)).rejects.toBe(unauthorized)
  expect(patch).toHaveBeenCalledTimes(1)
  expect(post).toHaveBeenCalledTimes(1)
  expect(store.getState().session).toBe('expired')
})
it('keeps the user signed in when logout is rejected', async () => {
  const { post, store, signIn, logout } = await setup()
  post.mockResolvedValueOnce(issued('old')).mockRejectedValueOnce(new Error('offline'))
  await signIn(input)
  await expect(logout()).rejects.toThrow('offline')
  expect(store.getState().session).toBe('active')
})
