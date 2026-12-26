import { afterEach, expect, it, vi } from 'vitest'
import { googleError, popupResult } from './google'

afterEach(() => vi.unstubAllGlobals())

it('accepts only a matching origin, popup and per-attempt identifier', () => {
  const origin = 'http://localhost:5173'
  vi.stubGlobal('window', { location: { origin } })
  const popup = {} as Window
  const data = { type: 'planova-google', attempt: 'current', result: 'success' }
  const event = { origin, source: popup, data }
  const check = (changes: Partial<MessageEvent>) =>
    popupResult({ ...event, ...changes } as MessageEvent, popup, 'current')
  expect(check({})).toBe('success')
  expect(check({ origin: 'https://example.invalid' })).toBeUndefined()
  expect(check({ source: {} as Window })).toBeUndefined()
  expect(check({ data: { ...data, attempt: 'old' } })).toBeUndefined()
  expect(check({ data: { ...data, type: 'unrelated' } })).toBeUndefined()
  expect(check({ data: null })).toBeUndefined()
})

it('does not display raw provider errors or inherited property values', () => {
  expect(googleError('private failure details')).toBe(googleError('authentication_failed'))
  expect(googleError('constructor')).toBe(googleError('authentication_failed'))
})
