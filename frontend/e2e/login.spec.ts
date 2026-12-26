import { expect, test, type Page } from '@playwright/test'
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (route) =>
    route.fulfill({ json: { google: false } }),
  )
})

async function fill(page: Page) {
  await page.getByLabel('Email address').fill('ada@example.test')
  await page.getByLabel('Password', { exact: true }).fill(' 123456 ')
}
const session = { tokenType: 'Bearer', expiresIn: 900, accessToken: 'synthetic-access' }
test('signs in, restores once after reload and clears the hint after lost rotation', async ({
  page,
}) => {
  let refreshes = 0
  await page.route('**/api/v1/auth/login', async (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().postDataJSON()).toEqual({
      email: 'ada@example.test',
      password: ' 123456 ',
    })
    await route.fulfill({
      json: session,
      headers: {
        'Set-Cookie': 'planova_refresh=synthetic; HttpOnly; SameSite=Strict; Path=/api/v1/auth',
      },
    })
  })
  await page.route('**/api/v1/auth/refresh', async (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().postData()).toBeNull()
    expect(await route.request().headerValue('cookie')).toContain('planova_refresh=synthetic')
    if (++refreshes === 1) await route.fulfill({ json: { ...session, accessToken: 'rotated' } })
    else await route.abort()
  })
  await page.goto('/')
  await page.getByRole('link', { name: 'Sign in' }).click()
  await fill(page)
  await page.getByRole('button', { name: 'Sign in' }).click()
  const success = page.getByRole('heading', { name: /signed in/i })
  await expect(success).toBeVisible()
  const storage = await page.evaluate(() => JSON.stringify([localStorage, sessionStorage]))
  expect(storage).not.toContain('synthetic')
  const cookies = await page.context().cookies()
  expect(cookies.find((cookie) => cookie.name === 'planova_refresh')?.httpOnly).toBe(true)
  await page.reload()
  await expect(success).toBeVisible()
  expect(refreshes).toBe(1)
  await page.reload()
  await expect(page.getByRole('alert')).toContainText('session ended')
  await page.reload()
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible()
  expect(refreshes).toBe(2)
})
test('handles login rejection without automatic retry or refresh', async ({ page }) => {
  const statuses = [401, 403, 400, 500]
  let calls = 0
  await page.route('**/api/v1/auth/**', async (route) => {
    if (route.request().url().endsWith('/providers')) return route.fallback()
    expect(route.request().url()).toMatch(/\/login$/)
    await route.fulfill({ status: statuses[calls++], json: {} })
  })
  await page.goto('/login')
  const submit = page.getByRole('button', { name: 'Sign in' })
  await submit.click()
  await expect(page.getByRole('alert')).toHaveCount(2)
  await fill(page)
  for (const message of ['incorrect', 'unavailable', 'Check your email', 'connection']) {
    await submit.click()
    await expect(page.getByRole('alert')).toContainText(message)
  }
  expect(calls).toBe(4)
})
