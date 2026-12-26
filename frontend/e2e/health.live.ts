import { test, expect } from '@playwright/test'

test('Vite proxies the live Spring Boot health request', async ({ page, baseURL }) => {
  const response = page.waitForResponse(
    (r) => r.url() === baseURL + '/actuator/health' && r.request().method() === 'GET',
  )
  await page.goto('/foundation/connectivity')
  const health = await response
  expect(health.status()).toBe(200)
  expect(await health.json()).toMatchObject({ status: 'UP' })
  await expect(page.getByText('Backend is healthy')).toBeVisible()
})
