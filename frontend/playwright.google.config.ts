import { defineConfig } from '@playwright/test'
import config from './playwright.config.js'

export default defineConfig({
  ...config,
  testMatch: ['**/*.google.ts', '**/*.spec.ts'],
  use: { ...config.use, baseURL: 'http://localhost:5176' },
  webServer: {
    command: 'npm run dev -- --port 5176 --strictPort --bypass-lock',
    url: 'http://localhost:5176',
    reuseExistingServer: false,
    timeout: 60000,
  },
})
