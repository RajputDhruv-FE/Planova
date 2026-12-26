import { defineConfig } from '@playwright/test'

const baseURL = 'http://localhost:5174'
const ci = !!process.env.CI
export default defineConfig({
  testDir: './e2e',
  testMatch: '**/*.spec.ts',
  workers: 1,
  retries: ci ? 1 : 0,
  forbidOnly: ci,
  timeout: 30000,
  expect: { timeout: 10000 },
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL,
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    video: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { browserName: 'chromium' } }],
  webServer: {
    command: 'npm run dev -- --port 5174 --strictPort',
    env: { VITE_GOOGLE_AUTH_ENABLED: 'false' },
    url: baseURL,
    reuseExistingServer: false,
    timeout: 60000,
  },
})
