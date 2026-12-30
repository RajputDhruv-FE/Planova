import { test, expect } from '@playwright/test'

const item = {
  id: '5',
  workspaceId: '3',
  name: 'Campaign',
  description: 'Annual launch',
  startDate: '2030-01-01',
  targetDeadline: '2030-04-01',
  archived: false,
  workspaceArchived: false,
  role: 'MEMBER',
  createdBy: '1',
  version: 0,
  graphVersion: 0,
  canManage: false,
}
const person = { userId: '2', name: 'Ada', role: 'MEMBER' }
test.beforeEach(async ({ page }) => {
  await page.addInitScript("sessionStorage.setItem('planova.session','1')")
  await page.route('**/api/v1/auth/refresh', (r) =>
    r.fulfill({ json: { accessToken: 'synthetic', tokenType: 'Bearer', expiresIn: 900 } }),
  )
  await page.route('**/api/v1/projects/5', (r) => r.fulfill({ json: item }))
  await page.route('**/projects/5/members?*', (r) =>
    r.fulfill({ json: { items: [person], total: 1, page: 0, size: 20 } }),
  )
  await page.route('**/projects/5/invites?*', (r) =>
    r.fulfill({ json: { items: [], total: 0, page: 0, size: 20 } }),
  )
})
test('a member can read the roster but cannot open settings', async ({ page }) => {
  await page.goto('/p/5/settings')
  await expect(page).toHaveURL(/\/p\/5$/)
  await expect(page.getByText('Ada')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Settings' })).toHaveCount(0)
  await expect(page.getByText('Invite member')).toHaveCount(0)
})
test('workspace archive prevents all project changes including restore', async ({ page }) => {
  await page.route('**/projects/5', (r) =>
    r.fulfill({
      json: { ...item, canManage: true, workspaceArchived: true, archived: true, role: null },
    }),
  )
  await page.goto('/p/5/settings')
  await expect(page.getByText(/Workspace archived/)).toBeVisible()
  await expect(
    page.getByRole('button', { name: /Restore project|Invite member|Make manager|Save changes/ }),
  ).toHaveCount(0)
})
test('stale edit reloads current data and does not replay', async ({ page }) => {
  let writes = 0
  await page.route('**/projects/5', (r) => {
    if (r.request().method() === 'PATCH') {
      writes++
      expect(r.request().postDataJSON().version).toBe(0)
      return r.fulfill({ status: 409, json: { code: 'STALE_PROJECT' } })
    }
    return r.fulfill({
      json: { ...item, canManage: true, name: writes ? 'Latest' : 'Campaign', version: writes },
    })
  })
  await page.goto('/p/5/settings')
  const name = page.getByLabel('Project name')
  await name.fill('Updated')
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(name).toHaveValue('Latest')
  expect(writes).toBe(1)
})
test('a manager promotes a member using the current project version', async ({ page }) => {
  let version = 0
  await page.route('**/projects/5', (r) =>
    r.fulfill({ json: { ...item, role: 'MANAGER', canManage: true, version } }),
  )
  await page.route('**/projects/5/members?*', (r) =>
    r.fulfill({
      json: {
        items: [{ ...person, role: version ? 'MANAGER' : 'MEMBER' }],
        total: 1,
        size: 20,
        page: 0,
      },
    }),
  )
  await page.route('**/projects/5/members/2', (r) => {
    expect(r.request().postDataJSON()).toEqual({ role: 'MANAGER', version: 0 })
    version++
    return r.fulfill({ status: 204 })
  })
  await page.goto('/p/5/settings')
  await page.getByRole('button', { name: 'Make manager' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Make manager' }).click()
  await expect(page.getByRole('button', { name: 'Make member' })).toBeVisible()
})
test('project preview explains workspace access and requires explicit acceptance', async ({
  page,
}) => {
  let joins = 0
  await page.route('**/invites/preview', (r) =>
    r.fulfill({
      json: {
        workspaceName: 'Studio',
        projectName: 'Campaign',
        role: 'MANAGER',
        expiresAt: '2030-01-01T00:00:00Z',
      },
    }),
  )
  await page.route('**/invites/accept', (r) => {
    joins++
    return joins === 1
      ? r.fulfill({ status: 409, json: { code: 'WORKSPACE_ADMIN_INVITATION_PENDING' } })
      : r.fulfill({ json: { workspaceId: '3', projectId: '5' } })
  })
  await page.goto('/invite#token=' + 'a'.repeat(43))
  await expect(page.getByText(/belongs to Studio/)).toBeVisible()
  await expect(page.getByText(/Join as a project manager/)).toBeVisible()
  expect(joins).toBe(0)
  const accept = page.getByRole('button', { name: 'Accept invitation' })
  await accept.click()
  await expect(page.getByRole('alert')).toContainText('workspace admin invitation')
  await accept.click()
  await expect(page).toHaveURL(/\/p\/5$/)
})
