import { expect, it, vi } from 'vitest'
import { registration, createAccount } from './registration'
import { apiClient } from './client'
import contract from '../../../docs/Planova.openapi.json'

it('accepts the OpenAPI registration examples without issuing a session', async () => {
  const { Registration, Registered } = contract.components.schemas
  const post = vi
    .spyOn(apiClient, 'post')
    .mockResolvedValueOnce({ status: 201, data: Registered.example })
  await expect(createAccount(registration.parse(Registration.example))).resolves.toEqual(
    Registered.example,
  )
  expect(post).toHaveBeenCalledWith('/auth/register', Registration.example)
})

const input = { name: 'Ada', email: 'ada@example.test', password: ' 123456 ' }
it('normalizes contact fields and preserves password spaces', () => {
  expect(registration.parse({ ...input, name: ' Ada ', email: ' ada@example.test ' })).toEqual(
    input,
  )
})
it('counts Unicode code points and encoded password bytes', () => {
  expect(
    registration.safeParse({ ...input, name: '😀'.repeat(100), password: 'é'.repeat(36) }).success,
  ).toBe(true)
  for (const invalid of [
    { name: '😀' },
    { name: 'a'.repeat(101) },
    { password: 'é'.repeat(37) },
    { password: '1234567' },
    { email: 'invalid' },
    { email: 'a'.repeat(250) + '@t.io' },
    { name: 'a\u0000b' },
    { password: 'abcdefgh\ud800' },
  ]) {
    expect(registration.safeParse({ ...input, ...invalid }).success).toBe(false)
  }
})
it('requires 201 and a profile with a string id', async () => {
  const data = { id: '42', name: input.name, email: input.email, version: 0 }
  const post = vi.spyOn(apiClient, 'post')
  post
    .mockResolvedValueOnce({ status: 201, data })
    .mockResolvedValueOnce({ status: 200, data })
    .mockResolvedValueOnce({ status: 201, data: { ...data, id: 42 } })
  await expect(createAccount(input)).resolves.toEqual(data)
  expect(post).toHaveBeenCalledWith('/auth/register', input)
  await expect(createAccount(input)).rejects.toThrow()
  await expect(createAccount(input)).rejects.toThrow()
})
