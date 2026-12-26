import { defineConfig } from '@playwright/test'
import config from './playwright.config.js'

export default defineConfig({
  ...config,
  testMatch: '**/*.google.ts',
  use: { ...config.use, baseURL: 'http://localhost:5176' },
  webServer: {
    command: 'npm run dev -- --port 5176 --strictPort --bypass-lock',
    env: {
      VITE_GOOGLE_AUTH_ENABLED: 'true',
      VITE_GOOGLE_CLIENT_ID: 'offline.apps.googleusercontent.com',
    },
    url: 'http://localhost:5176',
    reuseExistingServer: false,
    timeout: 60000,
  },
})
