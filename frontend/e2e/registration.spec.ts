import { expect, test, type Page } from '@playwright/test'
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (route) =>
    route.fulfill({ json: { google: false } }),
  )
})

const endpoint = '**/api/v1/auth/register'
const submit = (page: Page) => page.getByRole('button', { name: 'Create account' })
async function fill(page: Page) {
  await page.getByLabel('Full name').fill(' Ada ')
  await page.getByLabel('Email address').fill('Ada@example.test')
  await page.getByLabel('Password', { exact: true }).fill(' 123456 ')
}

test('registers once on mobile without starting a session', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 800 })
  let requests = 0
  let release!: () => void
  const pending = new Promise<void>((resolve) => {
    release = resolve
  })
  await page.route(endpoint, async (route) => {
    requests++
    const request = route.request()
    expect(request.method()).toBe('POST')
    expect(request.postDataJSON()).toEqual({
      name: 'Ada',
      email: 'Ada@example.test',
      password: ' 123456 ',
    })
    await pending
    await route.fulfill({
      status: 201,
      json: { name: 'Ada', id: '1', email: 'ada@example.test', version: 0 },
    })
  })
  await page.goto('/')
  await page.getByRole('link', { name: 'Create account' }).click()
  await submit(page).click()
  await expect(page.getByRole('alert')).toHaveCount(3)
  await fill(page)
  await page.getByRole('button', { name: 'Show password' }).click()
  await expect(page.getByLabel('Password', { exact: true })).toHaveAttribute('type', 'text')
  await submit(page).click()
  await expect(page.getByRole('button', { name: /Creating account/ })).toBeDisabled()
  release()
  await expect(page.getByRole('status')).toContainText('Sign in separately')
  expect(requests).toBe(1)
  await expect(page.getByLabel('Password', { exact: true })).toHaveCount(0)
})

test('surfaces duplicate, field, malformed and network failures without retrying', async ({
  page,
}) => {
  let calls = 0
  await page.route(endpoint, (route) => {
    switch (++calls) {
      case 1:
        return route.fulfill({ status: 409, json: { code: 'EMAIL_EXISTS' } })
      case 2:
        return route.fulfill({ status: 422, json: { fieldErrors: { name: 'Check this name.' } } })
      case 3:
        return route.fulfill({ status: 400, json: { code: 'MALFORMED_REQUEST' } })
      default:
        return route.abort()
    }
  })
  await page.goto('/register')
  await fill(page)
  for (const message of [
    'already uses',
    'Check this name',
    'Check your details',
    'Check your connection',
  ]) {
    await submit(page).click()
    await expect(page.getByRole('alert')).toContainText(message)
  }
  expect(calls).toBe(4)
})
