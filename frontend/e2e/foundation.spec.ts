import { test, expect } from '@playwright/test'

test('home, UI foundation and unknown route recovery', async ({ page }) => {
  const home = page.getByRole('heading', { name: 'Welcome to Planova' })
  await page.goto('/')
  await expect(home).toBeVisible()
  await page.getByRole('navigation').getByRole('link', { name: 'UI Foundation' }).click()
  await expect(page).toHaveURL('/foundation')
  await expect(page.getByRole('heading', { level: 1, name: 'Planova' })).toBeVisible()
  await page.goto('/missing-page')
  await expect(page.getByRole('heading', { name: 'Page not found' })).toBeVisible()
  await page.getByRole('link', { name: 'Return home' }).click()
  await expect(home).toBeVisible()
})

test('theme overrides persist and system follows media changes', async ({ page }) => {
  await page.emulateMedia({ colorScheme: 'dark' })
  await page.goto('/foundation/state')
  const root = page.locator('html')
  const theme = (name: string) =>
    page.getByRole('group', { name: 'Color theme' }).getByRole('button', { name })
  await theme('Light').click()
  await expect(root).not.toHaveClass(/\bdark\b/)
  await page.emulateMedia({ colorScheme: 'light' })
  await theme('Dark').click()
  await expect(root).toHaveClass(/\bdark\b/)
  await page.reload()
  await expect(theme('Dark')).toHaveAttribute('aria-pressed', 'true')
  await expect(root).toHaveClass(/\bdark\b/)
  await theme('System').click()
  await expect(theme('System')).toHaveAttribute('aria-pressed', 'true')
  await expect(root).not.toHaveClass(/\bdark\b/)
  await page.emulateMedia({ colorScheme: 'dark' })
  await expect(root).toHaveClass(/\bdark\b/)
})

test('preferences survive client navigation and reset to defaults', async ({ page }) => {
  await page.goto('/foundation/state')
  await expect(page.getByRole('heading', { name: 'State Management Verification' })).toBeVisible()
  await page.getByRole('button', { name: 'Toggle sidebar' }).click()
  await page.getByRole('button', { name: /^board$/i }).click()
  await page.getByRole('link', { name: 'UI components' }).click()
  await expect(page).toHaveURL('/foundation')
  await page.goBack()
  await expect(page.getByText('Collapsed', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: /^board$/i, pressed: true })).toBeVisible()
  await page.getByRole('button', { name: 'Reset preferences' }).click()
  await expect(page.getByText('Expanded', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: /^list$/i, pressed: true })).toBeVisible()
})

test('query loads, refetches, invalidates and recovers from simulated error', async ({ page }) => {
  await page.clock.install()
  await page.clock.pauseAt(new Date(Date.now() + 60000))
  await page.goto('/foundation/state')
  // React schedules the Suspense reveal on the paused clock. Advance in
  // small steps so we still observe the query before its 800 ms response.
  await expect
    .poll(async () => {
      await page.clock.runFor(100)
      return page.getByRole('heading', { name: 'State Management Verification' }).isVisible()
    })
    .toBe(true)
  await expect(page.getByText('Status: pending')).toBeVisible()
  await page.clock.runFor(1000)
  await expect(page.getByText('TanStack Query is working')).toBeVisible()
  const stamp = page.getByText(/^Fetched at:/)
  for (const name of ['Refetch', 'Invalidate cache']) {
    const previous = await stamp.innerText()
    await page.getByRole('button', { name }).click()
    await page.clock.runFor(1000)
    await expect(stamp).not.toHaveText(previous)
    await expect(page.getByText('Fetch: idle')).toBeVisible()
  }
  await page.getByRole('button', { name: 'Simulate error' }).click()
  await page.clock.runFor(1000)
  await expect(page.getByText('Simulated query failure')).toBeVisible()
  await page.getByRole('button', { name: 'Restore success' }).click()
  await expect(page.getByText('Status: success')).toBeVisible()
})
