import { defineConfig } from '@playwright/test'
import config from './playwright.config.js'

export default defineConfig({
  ...config,
  testMatch: '**/*.live.ts',
  webServer: [
    {
      command: 'powershell.exe -NoProfile -File ../scripts/Run-BackendTests.ps1 -Serve',
      port: 18082,
      reuseExistingServer: false,
      timeout: 120000,
    },
    {
      command: 'npm run dev -- --port 5174 --strictPort --bypass-lock',
      env: { PLANOVA_LIVE_TEST: 'true' },
      url: 'http://localhost:5174',
      reuseExistingServer: false,
    },
  ],
})
