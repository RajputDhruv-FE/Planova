import { test, expect } from '@playwright/test'

const token = 'a'.repeat(43)
const info = { role: 'ADMIN', expiresAt: '2030-01-01T12:00:00Z' }
const session = { tokenType: 'Bearer', accessToken: 'synthetic', expiresIn: 900 }
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/auth/providers', (r) => r.fulfill({ json: { google: false } }))
  await page.route('**/api/v1/workspaces/9', (r) =>
    r.fulfill({
      json: { id: '9', createdBy: '1', role: 'ADMIN', archived: false, version: 7, name: 'Studio' },
    }),
  )
  await page.route('**/api/v1/workspaces/9/members?*', (r) =>
    r.fulfill({ json: { items: [], page: 0, size: 20, total: 0 } }),
  )
})
test('admin handles delivery failure, rotation and versioned revoke', async ({ page }) => {
  await page.addInitScript("sessionStorage.setItem('planova.session','1')")
  await page.route('**/api/v1/auth/refresh', (r) => r.fulfill({ json: session }))
  let version = 0
  const email = 'guest@example.test'
  await page.route('**/workspaces/9/invites**', (r) => {
    const request = r.request()
    const item = () => ({
      ...info,
      email,
      id: '2',
      version,
      deliveryStatus: version === 1 ? 'FAILED' : 'SENT',
    })
    if (request.method() === 'GET')
      return r.fulfill({
        json: { items: version ? [item()] : [], page: 0, size: 20, total: version ? 1 : 0 },
      })
    if (request.method() === 'DELETE') {
      expect(request.url()).toContain('/2?version=2')
      version = 0
      return r.fulfill({ status: 204 })
    }
    expect(request.postDataJSON()).toEqual(version ? { version: 1 } : { email, role: 'ADMIN' })
    version++
    return r.fulfill({ status: version === 1 ? 201 : 200, json: item() })
  })
  await page.goto('/w/9/members')
  const click = (name: string) => page.getByRole('button', { name, exact: true }).click()
  await click('Invite member')
  await page.getByLabel('Email address').fill(email)
  await page.getByLabel('Workspace role').selectOption('ADMIN')
  await click('Send invitation')
  await expect(page.getByText('Delivery failed', { exact: true })).toBeVisible()
  await click('Resend')
  await click('Resend invitation')
  await expect(page.getByText('Sent', { exact: true })).toBeVisible()
  await click('Revoke')
  await click('Revoke invitation')
  await expect(page.getByText(/No pending invitations/)).toBeVisible()
  expect(version).toBe(0)
})
test('preview survives registration and password sign-in and requires explicit acceptance', async ({
  page,
}) => {
  let accepted = 0
  await page.route('**/api/v1/auth/login', (r) => r.fulfill({ json: session }))
  await page.route('**/api/v1/invites/preview', (r) => {
    expect(r.request().postDataJSON()).toEqual({ token })
    return r.fulfill({ json: { ...info, workspaceName: 'Studio' } })
  })
  await page.route('**/api/v1/invites/accept', (r) => {
    expect(r.request().headers().authorization).toBe('Bearer synthetic')
    expect(r.request().postDataJSON()).toEqual({ token })
    accepted++
    return r.fulfill({ json: { workspaceId: '9' } })
  })
  await page.route('**/workspaces/9/invites?*', (r) =>
    r.fulfill({ json: { items: [], page: 0, size: 20, total: 0 } }),
  )
  await page.goto('/invite#token=' + token)
  await expect(page).toHaveURL(/\/invite$/)
  await page.route('**/api/v1/auth/register', (r) =>
    r.fulfill({
      status: 201,
      json: { id: '5', email: 'guest@example.test', name: 'Guest', version: 0 },
    }),
  )
  await page.locator('section').getByRole('link', { name: 'Create account' }).click()
  await page.getByLabel('Full name').fill('Guest')
  await page.getByLabel('Email address').fill('guest@example.test')
  await page.getByLabel('Password', { exact: true }).fill('Example-123')
  await page.getByRole('button', { name: 'Create account' }).click()
  await page.getByRole('status').getByRole('link', { name: 'Sign in' }).click()
  await page.getByLabel('Email address').fill('guest@example.test')
  await page.getByLabel('Password', { exact: true }).fill('Example-123')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  const accept = page.getByRole('button', { name: 'Accept invitation' })
  await expect(accept).toBeVisible()
  expect(accepted).toBe(0)
  await accept.click()
  await expect(page).toHaveURL(/members$/)
  expect(accepted).toBe(1)
})
test('unavailable invitation is never actionable', async ({ page }) => {
  await page.route('**/api/v1/invites/preview', (r) => r.fulfill({ status: 404 }))
  await page.goto('/invite#token=' + token)
  await expect(page.getByRole('alert')).toContainText('expired')
  await expect(page.getByText('Accept invitation')).toHaveCount(0)
})
