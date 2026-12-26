import { test, expect, type Page } from '@playwright/test'
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (route) =>
    route.fulfill({ json: { google: false } }),
  )
})

const profile = { id: '42', name: 'Ada', email: 'ada@example.test', version: 0 }
async function openProfile(page: Page) {
  await page.route('**/api/v1/auth/login', (route) =>
    route.fulfill({ json: { accessToken: 'synthetic', tokenType: 'Bearer', expiresIn: 900 } }),
  )
  await page.goto('/login')
  await page.getByLabel('Email address').fill(profile.email)
  await page.getByLabel('Password', { exact: true }).fill(' 123456 ')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByRole('button', { name: 'Account' }).click()
  await page.getByRole('menuitem', { name: 'Profile' }).click()
  await expect(page.getByLabel('Full name')).toHaveValue('Ada')
}
test('protects the profile route without requesting private data', async ({ page }) => {
  let calls = 0
  await page.route('**/api/v1/auth/**', (route) => {
    if (route.request().url().endsWith('/providers')) return route.fallback()
    calls++
    return route.abort()
  })
  await page.goto('/profile')
  await expect(page).toHaveURL(/\/login$/)
  expect(calls).toBe(0)
})
test('recovers stale edits, uses the latest version and logs out', async ({ page }) => {
  let version = 0
  let edits = 0
  await page.route('**/api/v1/auth/me', async (route) => {
    const request = route.request()
    expect(request.headers().authorization).toBe('Bearer synthetic')
    if (request.method() === 'GET')
      return route.fulfill({ json: { ...profile, name: version ? 'Ada Smith' : 'Ada', version } })
    expect(request.method()).toBe('PATCH')
    expect(request.postDataJSON()).toEqual({ name: 'Ada Brown', version })
    version++
    if (++edits === 1) return route.fulfill({ status: 409, json: { code: 'STALE_PROFILE' } })
    return route.fulfill({ json: { ...profile, name: 'Ada Brown', version } })
  })
  let exits = 0
  await page.route('**/api/v1/auth/logout', (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().headers().authorization).toBeUndefined()
    expect(route.request().postData()).toBeNull()
    if (++exits === 1) return route.fulfill({ status: 403, json: { code: 'ORIGIN_DENIED' } })
    return route.fulfill({ status: 204 })
  })
  await openProfile(page)
  await expect(page.getByLabel('Email address')).not.toBeEditable()
  const name = page.getByLabel('Full name')
  const save = page.getByRole('button', { name: 'Save changes' })
  await name.fill('A')
  await save.click()
  await expect(page.getByText('Use 2 to 100 characters.')).toBeVisible()
  await name.fill(' Ada Brown ')
  await save.click()
  await expect(name).toHaveValue('Ada Smith')
  await expect(page.getByText(/changed elsewhere/)).toBeVisible()
  await name.fill('Ada Brown')
  await save.click()
  await expect(save).toBeDisabled()
  await expect(page.getByText('Profile saved.')).toBeVisible()
  expect(edits).toBe(2)
  for (let i = 0; i < 2; i++) {
    await page.getByRole('button', { name: 'Account' }).click()
    await page.getByRole('menuitem', { name: 'Sign out' }).click()
    if (!i) await expect(page.getByText(/sign out. Please try again/)).toBeVisible()
  }
  await expect(page).toHaveURL(/\/login$/)
  await page.goto('/profile')
  await expect(page).toHaveURL(/\/login$/)
})
test('validates confirmation locally and signs out after changing password on mobile', async ({
  page,
}) => {
  await page.setViewportSize({ width: 375, height: 812 })
  await page.route('**/api/v1/auth/me', (route) => route.fulfill({ json: profile }))
  let changes = 0
  await page.route('**/api/v1/auth/change-password', (route) => {
    expect(route.request().headers().authorization).toBe('Bearer synthetic')
    expect(route.request().postDataJSON()).toEqual({
      currentPassword: ' 123456 ',
      newPassword: ' 654321 ',
    })
    if (++changes === 1)
      return route.fulfill({ status: 422, json: { code: 'CURRENT_PASSWORD_INVALID' } })
    return route.fulfill({ status: 204 })
  })
  await openProfile(page)
  await page.getByLabel('Current password').fill(' 123456 ')
  await page.getByLabel('New password', { exact: true }).fill(' 654321 ')
  const submit = page.getByRole('button', { name: 'Update password' })
  await submit.click()
  await expect(page.getByText('Passwords do not match.')).toBeVisible()
  expect(changes).toBe(0)
  await page.getByLabel('Confirm new password').fill(' 654321 ')
  await submit.click()
  await expect(page.getByText('Current password is incorrect.')).toBeVisible()
  await submit.click()
  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible()
  expect(changes).toBe(2)
})
