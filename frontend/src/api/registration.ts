import { z } from 'zod'
import { apiClient } from './client'

const validText = z
  .string()
  .refine(
    (value) => !/[\uD800-\uDFFF]/u.test(value) && !value.includes(String.fromCharCode(0)),
    'Remove invalid characters.',
  )

export const registration = z.object({
  name: validText
    .transform((value) => value.trim())
    .refine((value) => {
      const length = Array.from(value).length
      return length >= 2 && length <= 100
    }, 'Use 2 to 100 characters.'),
  email: validText
    .transform((value) => value.trim())
    .pipe(
      z
        .string()
        .max(254)
        .pipe(z.email({ pattern: z.regexes.html5Email, error: 'Enter a valid email address.' })),
    ),
  password: validText.refine((value) => {
    const bytes = new TextEncoder().encode(value).length
    return bytes >= 8 && bytes <= 72
  }, 'Use 8 to 72 UTF-8 bytes.'),
})

export const profile = z.object({
  id: z.string().min(1),
  name: z.string(),
  email: z.string(),
  version: z.number().int().nonnegative(),
  hasPassword: z.boolean().optional(),
  authProviders: z.array(z.enum(['GOOGLE', 'PASSWORD'])).optional(),
})

export async function createAccount(input: z.output<typeof registration>) {
  const response = await apiClient.post<unknown>('/auth/register', input)
  if (response.status !== 201) throw new Error('Unexpected registration status')
  return profile.parse(response.data)
}
