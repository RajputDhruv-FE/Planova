import { test, expect } from '@playwright/test'

const item = {
  id: '11',
  createdBy: '1',
  name: 'Studio',
  role: 'ADMIN',
  version: 0,
  archived: false,
}
const person = { userId: '2', name: 'Ada', role: 'MEMBER' }
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/workspaces/11/invites?*', (route) =>
    route.fulfill({ json: { items: [], total: 0, page: 0, size: 20 } }),
  )
  await page.addInitScript("sessionStorage.setItem('planova.session','1')")
  await page.route('**/api/v1/auth/refresh', (route) =>
    route.fulfill({ json: { accessToken: 'synthetic', tokenType: 'Bearer', expiresIn: 900 } }),
  )
})
test('members can read the roster without administrator controls', async ({ page }) => {
  await page.route('**/api/v1/workspaces/11', (route) =>
    route.fulfill({ json: { ...item, role: 'MEMBER' } }),
  )
  await page.route('**/api/v1/workspaces/11/members?*', (route) =>
    route.fulfill({ json: { items: [person], page: 0, size: 20, total: 1 } }),
  )
  await page.goto('/w/11/settings')
  await expect(page.getByText('Ada')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Settings' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Remove member' })).toHaveCount(0)
})
test('admin promotes an existing member and loads the updated version', async ({ page }) => {
  let version = 0
  await page.route('**/api/v1/workspaces/11', (route) =>
    route.fulfill({ json: { ...item, version } }),
  )
  await page.route('**/api/v1/workspaces/11/members?*', (route) =>
    route.fulfill({
      json: {
        items: [{ ...person, role: version ? 'ADMIN' : 'MEMBER' }],
        page: 0,
        size: 20,
        total: 1,
      },
    }),
  )
  await page.route('**/api/v1/workspaces/11/members/2', (route) => {
    expect(route.request().method()).toBe('PATCH')
    expect(route.request().postDataJSON()).toEqual({ role: 'ADMIN', version: 0 })
    version++
    return route.fulfill({ status: 204 })
  })
  await page.goto('/w/11/members')
  await page.getByRole('button', { name: 'Make admin' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Make admin' }).click()
  await expect(page.getByRole('button', { name: 'Make member' })).toBeVisible()
  expect(version).toBe(1)
})
test('stale rename reloads the latest name without replaying the write', async ({ page }) => {
  let writes = 0
  await page.route('**/api/v1/workspaces/11', (route) => {
    if (route.request().method() === 'GET')
      return route.fulfill({
        json: { ...item, version: writes, name: writes ? 'Latest' : 'Studio' },
      })
    writes++
    return route.fulfill({ status: 409, json: { code: 'STALE_WORKSPACE' } })
  })
  await page.goto('/w/11/settings')
  await page.getByLabel('Workspace name').fill('Draft')
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(page.getByLabel('Workspace name')).toHaveValue('Latest')
  expect(writes).toBe(1)
})
