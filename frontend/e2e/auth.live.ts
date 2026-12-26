import { expect, test } from '@playwright/test'
import { z } from 'zod'
import contract from '../../docs/Planova.openapi.json' with { type: 'json' }

test.use({ trace: 'off', video: 'off', screenshot: 'off' })

test('password account round trip matches the OpenAPI responses', async ({ page, baseURL }) => {
  expect(baseURL).toBe('http://localhost:5174')
  const schemas = contract.components.schemas
  const email = 'contract-' + crypto.randomUUID() + '@example.invalid'
  const password = schemas.Registration.example.password
  async function check(
    path: string,
    method: string,
    status: number,
    schema?: keyof typeof schemas,
  ) {
    const res = await page.waitForResponse(
      (r) => r.url() === baseURL + '/api/v1/auth/' + path && r.request().method() === method,
    )
    expect(res.status()).toBe(status)
    if (schema) {
      expect(res.headers()['content-type']).toContain(
        schema === 'Problem' ? 'application/problem+json' : 'application/json',
      )
      const parsed = z
        .fromJSONSchema(schemas[schema] as z.core.JSONSchema.JSONSchema)
        .safeParse(await res.json())
      expect(parsed.success, path + ' must match ' + schema).toBe(true)
    }
  }
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  async function fill(secret: string) {
    await page.getByLabel('Email address').fill(email)
    await page.getByLabel('Password', { exact: true }).fill(secret)
  }
  await page.goto('/register')
  await page.getByLabel('Full name').fill('Contract Test')
  await fill(password)
  await Promise.all([
    check('register', 'POST', 201, 'Registered'),
    button('Create account').click(),
  ])
  await page.goto('/login')
  await fill('incorrect-example')
  await Promise.all([check('login', 'POST', 401, 'Problem'), button('Sign in').click()])
  await expect(page.getByRole('alert')).toContainText('incorrect')
  async function login(secret: string) {
    await fill(secret)
    await Promise.all([check('login', 'POST', 200, 'Session'), button('Sign in').click()])
    await expect(button('Account')).toBeVisible()
  }
  await login(password)
  await Promise.all([check('refresh', 'POST', 200, 'Session'), page.reload()])
  await button('Account').click()
  await Promise.all([
    check('me', 'GET', 200, 'Profile'),
    page.getByRole('menuitem', { name: 'Profile' }).click(),
  ])
  await page.getByLabel('Full name').fill('Updated Name')
  await Promise.all([check('me', 'PATCH', 200, 'Profile'), button('Save changes').click()])
  const next = schemas.ChangePassword.example.newPassword
  await page.getByLabel('Current password').fill(password)
  await page.getByLabel('New password', { exact: true }).fill(next)
  await page.getByLabel('Confirm new password').fill(next)
  await Promise.all([check('change-password', 'POST', 204), button('Update password').click()])
  await expect(page).toHaveURL(/\/login$/)
  await login(next)
  await button('Account').click()
  await Promise.all([
    check('logout', 'POST', 204),
    page.getByRole('menuitem', { name: 'Sign out' }).click(),
  ])
  await expect(page).toHaveURL(/\/login$/)
})
