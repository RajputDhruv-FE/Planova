import { test, expect } from '@playwright/test'

const endpoint = '**/actuator/health'
const path = '/foundation/connectivity'
const healthy = { status: 'UP', groups: ['liveness', 'readiness'] }

test('health loading, groups, failed refresh and recovery', async ({ page }) => {
  let release!: () => void
  const gate = new Promise<void>((resolve) => {
    release = resolve
  })
  let status = 200
  await page.route(endpoint, async (route) => {
    await gate
    await route.fulfill({ status, json: status === 200 ? healthy : {} })
  })
  await page.clock.setFixedTime(new Date('2026-01-01T12:00:00Z'))
  await page.goto(path)
  await expect(page.getByRole('heading', { name: 'Backend Connectivity' })).toBeVisible()
  await expect(page.getByText('Connecting to backend...')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Checking backend...' })).toBeDisabled()
  release()
  const up = page.getByText('UP', { exact: true })
  const success = page.getByText('Backend is healthy')
  await expect(up).toBeVisible()
  await expect(success).toBeVisible()
  for (const group of healthy.groups)
    await expect(page.getByText(group, { exact: true })).toBeVisible()
  const timestamp = page.getByText('Last successful response').locator('+ p')
  await expect(timestamp).toHaveText(/\d/)
  const first = await timestamp.innerText()
  await page.clock.setFixedTime(new Date('2026-01-01T12:01:00Z'))
  const refresh = page.getByRole('button', { name: 'Refresh health' })
  status = 401
  await refresh.click()
  await expect(page.getByRole('alert')).toContainText('HTTP status: 401')
  await expect(up).toHaveCount(0)
  await expect(success).toHaveCount(0)
  await expect(timestamp).toHaveText(first)
  status = 200
  await refresh.click()
  await expect(success).toBeVisible()
  await expect(up).toBeVisible()
  await expect(page.getByRole('alert')).toHaveCount(0)
  await expect(timestamp).toHaveText(/\d/)
  await expect(timestamp).not.toHaveText(first)
  await page.getByRole('link', { name: 'State Verification' }).click()
  await expect(page).toHaveURL('/foundation/state')
})

for (const [status, kind, attempts] of [
  [200, 'UNKNOWN', 1],
  [401, 'UNAUTHORIZED', 1],
  [429, 'RATE_LIMITED', 1],
  [503, 'SERVER', 3],
  [0, 'NETWORK', 3],
] as const) {
  test('health ' + kind + ' settles after ' + attempts + ' attempt(s)', async ({ page }) => {
    let count = 0
    await page.route(endpoint, async (route) => {
      count++
      if (!status) await route.abort('failed')
      else await route.fulfill({ status, json: { status: 'INVALID' } })
    })
    await page.goto(path)
    const alert = page.getByRole('alert')
    await expect(alert).toContainText('Error type: ' + kind)
    if (status >= 400) await expect(alert).toContainText('HTTP status: ' + status)
    await expect(page.getByRole('button', { name: 'Refresh health' })).toBeEnabled()
    expect(count).toBe(attempts)
  })
}
