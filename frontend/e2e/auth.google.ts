import { expect, test, type Page } from '@playwright/test'

const challengeId = 'c'.repeat(43)
const nonce = 'n'.repeat(43)
async function install(page: Page) {
  await page.route('https://accounts.google.com/**', (route) =>
    route.fulfill({
      contentType: 'application/javascript',
      body: `let settings
    window.google = {accounts:{id:{
      initialize(options){ settings = options },
      renderButton(host){
        const button = document.createElement('button')
        button.textContent = 'Continue with Google'
        button.onclick = () => { if(settings.nonce === '${nonce}') settings.callback({credential:'synthetic-google'}) }
        host.appendChild(button)
      }
    }}}`,
    }),
  )
  await page.route('**/api/v1/auth/google/challenge', (route) =>
    route.fulfill({ json: { challengeId, nonce, expiresIn: 300 } }),
  )
  await page.route('**/api/v1/auth/google', async (route) => {
    expect(route.request().postDataJSON()).toEqual({ challengeId, idToken: 'synthetic-google' })
    await route.fulfill({
      json: { tokenType: 'Bearer', accessToken: 'synthetic-local', expiresIn: 900 },
    })
  })
}
function google(page: Page) {
  return page
    .frameLocator('iframe[title="Continue with Google"]')
    .getByRole('button', { name: 'Continue with Google' })
}

test('Google registration opens a passwordless profile', async ({ page }) => {
  await install(page)
  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({
      json: {
        id: '1',
        email: 'ada@example.test',
        name: 'Ada',
        version: 0,
        hasPassword: false,
        authProviders: ['GOOGLE'],
      },
    }),
  )
  await page.goto('/register')
  await google(page).click()
  await page.getByRole('link', { name: 'View profile' }).click()
  await expect(page.getByText('Google', { exact: true })).toBeVisible()
  await expect(page.getByLabel('Current password')).toHaveCount(0)
})

test('an invitation survives Google authentication in memory only', async ({ page }) => {
  await install(page)
  await page.goto('/invite#token=synthetic-invitation')
  await expect(page).toHaveURL(/\/login$/)
  await google(page).click()
  await expect(page).toHaveURL(/\/invite$/)
  await expect(page.getByRole('heading', { name: 'Invitation pending' })).toBeVisible()
  expect(
    await page.evaluate(() =>
      JSON.stringify([localStorage, sessionStorage, Reflect.get(globalThis, 'history').state]),
    ),
  ).not.toContain('synthetic-')
  await page.route('**/api/v1/auth/refresh', (route) => route.fulfill({ status: 401 }))
  await page.reload()
  await expect(page.getByText('Reopen your original invitation link.')).toBeVisible()
})

test('conflict requires an explicit fresh attempt', async ({ page }) => {
  await install(page)
  let attempts = 0
  await page.route('**/api/v1/auth/google', async (route) => {
    attempts++
    await route.fulfill({ status: 409, json: { code: 'ACCOUNT_LINK_REQUIRED' } })
  })
  await page.goto('/login')
  await google(page).click()
  await expect(page.getByText(/existing sign-in method/)).toBeVisible()
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(google(page)).toBeVisible()
  expect(attempts).toBe(1)
})

test('SDK failure keeps password login available', async ({ page }) => {
  await page.route('https://accounts.google.com/**', (route) => route.abort())
  await page.setViewportSize({ width: 375, height: 740 })
  await page.goto('/login')
  await expect(page.getByText(/Google sign-in is unavailable/)).toBeVisible()
  await expect(page.getByLabel('Email address')).toBeEditable()
})
