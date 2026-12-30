import { expect, test, type Page } from '@playwright/test'

const start = 'http://localhost:8080/oauth2/authorization/google*'
const base = 'http://localhost:5176'
const button = (page: Page) => page.getByRole('button', { name: 'Continue with Google' })

async function setup(page: Page, result = 'success') {
  const refreshes: Page[] = []
  const context = page.context()
  await context.route('**/api/v1/invites/preview', (route) =>
    route.fulfill({
      json: { workspaceName: 'Studio', role: 'MEMBER', expiresAt: '2030-01-01T00:00:00Z' },
    }),
  )
  await context.route('**/api/v1/auth/providers', (route) =>
    route.fulfill({ json: { google: true } }),
  )
  await context.route(start, (route) => {
    const url = new URL(route.request().url())
    expect(url.href).not.toContain('invitation')
    const popup = url.searchParams.get('popup')
    if (popup) expect(popup).toMatch(/^[a-f0-9]{32}$/)
    return route.fulfill({
      status: 303,
      headers: {
        Location: base + '/auth/callback?result=' + result + (popup ? '&popup=' + popup : ''),
      },
    })
  })
  await context.route('**/api/v1/auth/refresh', (route) => {
    refreshes.push(route.request().frame().page())
    return route.fulfill({
      json: { accessToken: 'synthetic-planova', tokenType: 'Bearer', expiresIn: 900 },
    })
  })
  await context.route('**/api/v1/auth/me', (route) =>
    route.fulfill({
      json: {
        id: '12',
        name: 'Ada',
        email: 'ada@example.test',
        version: 0,
        hasPassword: false,
        authProviders: ['GOOGLE'],
      },
    }),
  )
  return refreshes
}

for (const path of ['/login', '/register']) {
  test('full page authorization from ' + path + ' restores exactly once', async ({ page }) => {
    const refreshes = await setup(page)
    await page.goto(path)
    await button(page).click()
    await expect(page).toHaveURL(base + '/profile')
    await expect(page.getByText('Google', { exact: true })).toBeVisible()
    await expect(page.getByLabel('Current password')).toHaveCount(0)
    expect(refreshes.length).toBe(1)
    expect(await page.evaluate(() => JSON.stringify([sessionStorage, localStorage]))).not.toContain(
      'synthetic',
    )
  })
}

test('invitation stays in the opener and only the opener rotates', async ({ page }) => {
  const refreshes = await setup(page)
  await page.goto('/invite#token=synthetic-invitation' + 'x'.repeat(23))
  await page.getByRole('link', { name: 'Sign in', exact: true }).last().click()
  await expect(page).toHaveURL(/\/login$/)
  await button(page).click()
  await expect(page).toHaveURL(/\/invite$/)
  await expect(page.getByRole('heading', { name: 'Invitation pending' })).toBeVisible()
  expect(refreshes.length).toBe(1)
  expect(refreshes[0] === page).toBe(true)
  expect(
    await page.evaluate(() =>
      JSON.stringify([localStorage, sessionStorage, Reflect.get(globalThis, 'history').state]),
    ),
  ).not.toContain('synthetic')
  await page.reload()
  await expect(page.getByText('Reopen your original invitation link.')).toBeVisible()
})

test('blocked popup keeps email authentication available on mobile', async ({ page }) => {
  await setup(page)
  await page.setViewportSize({ width: 375, height: 740 })
  await page.addInitScript(() => Object.defineProperty(globalThis, 'open', { value: () => null }))
  await page.goto('/invite#token=synthetic-invitation' + 'x'.repeat(23))
  await page.getByRole('link', { name: 'Sign in', exact: true }).last().click()
  await button(page).click()
  await expect(page.getByRole('alert')).toContainText('Allow popups')
  await expect(page.getByLabel('Email address')).toBeEditable()
})

for (const [result, text] of [
  ['cancelled', 'cancelled'],
  ['account_conflict', 'existing sign-in method'],
  ['expired', 'expired'],
  ['rate_limited', 'Too many'],
  ['provider_unavailable', 'temporarily unavailable'],
  ['unexpected', 'failed'],
]) {
  test('handles ' + result + ' without rotating', async ({ page }) => {
    const refreshes = await setup(page, result)
    await page.goto('/login')
    await button(page).click()
    await expect(page.getByRole('alert')).toContainText(text)
    expect(refreshes.length).toBe(0)
    await expect(page).toHaveURL(base + '/auth/callback')
  })
}

test('closed popup keeps the invitation available for another attempt', async ({ page }) => {
  const refreshes = await setup(page)
  await page
    .context()
    .route(start, (route) => route.fulfill({ contentType: 'text/html', body: 'Cancelled' }))
  await page.goto('/invite#token=synthetic-invitation' + 'x'.repeat(23))
  await page.getByRole('link', { name: 'Sign in', exact: true }).last().click()
  const opened = page.waitForEvent('popup')
  await button(page).click()
  await (await opened).close()
  await expect(page.getByRole('alert')).toContainText('lost contact')
  await expect(button(page)).toBeEnabled()
  expect(refreshes.length).toBe(0)
})

test('disabled provider is hidden on both forms', async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (route) =>
    route.fulfill({ json: { google: false } }),
  )
  for (const path of ['/login', '/register']) {
    const ready = page.waitForResponse('**/api/v1/auth/providers')
    await page.goto(path)
    await ready
    await expect(button(page)).toHaveCount(0)
    await expect(page.getByLabel('Email address')).toBeEditable()
  }
})

test('a disconnected popup never rotates even if a previous tab hint exists', async ({ page }) => {
  const refreshes = await setup(page)
  await page.addInitScript(() => sessionStorage.setItem('planova.session', '1'))
  await page.goto('/auth/callback?result=success&popup=' + 'b'.repeat(32))
  await expect(page.getByRole('alert')).toContainText('original tab')
  expect(refreshes.length).toBe(0)
})

test('unavailable discovery does not block passwords', async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (route) => route.abort())
  await page.goto('/login')
  await expect(page.getByText(/still use email/)).toBeVisible()
  await expect(page.getByLabel('Email address')).toBeEditable()
  await expect(button(page)).toHaveCount(0)
})

test('project invitation returns to explicit acceptance after Google sign-in', async ({ page }) => {
  await setup(page)
  await page.route('**/api/v1/invites/preview', (route) =>
    route.fulfill({
      json: {
        workspaceName: 'Studio',
        projectName: 'New project',
        role: 'MANAGER',
        expiresAt: '2030-01-01T00:00:00Z',
      },
    }),
  )
  await page.goto('/invite#token=' + 'p'.repeat(43))
  await page.locator('section').getByRole('link', { name: 'Sign in' }).click()
  await button(page).click()
  await expect(page).toHaveURL(/\/invite$/)
  await expect(page.getByRole('heading', { name: 'New project' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Accept invitation' })).toBeEnabled()
})
